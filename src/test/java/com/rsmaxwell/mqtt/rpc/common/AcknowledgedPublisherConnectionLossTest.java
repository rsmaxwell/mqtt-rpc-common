package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.*;
import org.eclipse.paho.mqttv5.client.*;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** Destructive opt-in test: only the disposable broker created by run.sh. */
@Tag("mqtt-broker")
@Tag("mqtt-broker-loss")
class AcknowledgedPublisherConnectionLossTest {
    private static final InetAddress LOOPBACK;
    static {
        try { LOOPBACK = InetAddress.getByName("127.0.0.1"); }
        catch (UnknownHostException e) { throw new ExceptionInInitializerError(e); }
    }

    private static String docker(String... args) throws Exception {
        String[] command = new String[args.length+1];
        command[0] = "docker";
        System.arraycopy(args,0,command,1,args.length);
        Process p = new ProcessBuilder(command).redirectErrorStream(true).start();
        try {
            if (!p.waitFor(10,TimeUnit.SECONDS)) throw new IOException("Docker command timed out");
            String output = new String(p.getInputStream().readAllBytes(),StandardCharsets.UTF_8).trim();
            assertEquals(0,p.exitValue(),output);
            return output;
        } finally { if(p.isAlive()) p.destroyForcibly(); }
    }

    private static void verifyBroker(String id,int port) throws Exception {
        assertTrue(id.matches("[0-9a-f]{64}"),"Full disposable container ID required");
        assertEquals(id,docker("inspect","--format","{{.Id}}",id));
        assertTrue(docker("inspect","--format","{{.Name}}",id).matches("/mqtt-rpc-ap-test-[0-9]{14}-[0-9]+"));
        String labelsJson = docker(
            "inspect", "--format", "{{json .Config.Labels}}", id);
        assertEquals("acknowledged-publisher",
            new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(labelsJson)
                .path("org.rsmaxwell.mqtt-rpc.test")
                .asText());
        assertEquals("127.0.0.1:"+port,docker("port",id,"1883/tcp"));
        assertEquals("true",docker("inspect","--format","{{.State.Running}}",id));
    }

    // Preserve the MQTT fixed header and variable-length remaining-length field.
    private static byte[] packet(InputStream in,int expectedType) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int first = in.read();
        if(first<0 || first>>>4 != expectedType) throw new IOException("Expected MQTT packet type "+expectedType+", got "+first);
        out.write(first);
        int length=0, multiplier=1;
        for(int i=0;i<4;i++) {
            int b=in.read();
            if(b<0) throw new EOFException("Remaining length");
            out.write(b); length+=(b&127)*multiplier;
            if((b&128)==0) {
                if(length>65536) throw new IOException("Unexpected large test packet");
                byte[] body=in.readNBytes(length);
                if(body.length!=length) throw new EOFException("MQTT packet body");
                out.write(body); return out.toByteArray();
            }
            multiplier*=128;
        }
        throw new IOException("Malformed remaining length");
    }
    private static void send(OutputStream out,byte[] packet) throws IOException {
        out.write(packet); out.flush();
    }

    @Test @Timeout(90)
    void brokerKilledWithAcknowledgementOutstanding() throws Exception {
        int port=Integer.parseInt(System.getProperty("mqtt.test.port",""));
        String id=System.getProperty("mqtt.test.container","");
        assertTrue(port>0 && port<=65535);
        verifyBroker(id,port);
        CompletableFuture<Void> ackHeld=new CompletableFuture<>();
        ExecutorService workers=Executors.newFixedThreadPool(2);
        try(ServerSocket listener=new ServerSocket(0,1,LOOPBACK);
            Socket upstream=new Socket()) {
            listener.setSoTimeout(10000);
            upstream.connect(new InetSocketAddress(LOOPBACK,port),5000);
            upstream.setSoTimeout(40000);
            Future<Void> relay=workers.submit(()->{
                try(Socket downstream=listener.accept()) {
                    downstream.setSoTimeout(20000);
                    send(upstream.getOutputStream(),packet(downstream.getInputStream(),1));
                    send(downstream.getOutputStream(),packet(upstream.getInputStream(),2));
                    byte[] publish=packet(downstream.getInputStream(),3);
                    assertEquals(1,(publish[0]>>>1)&3,"QoS 1");
                    send(upstream.getOutputStream(),publish);
                    packet(upstream.getInputStream(),4); // PUBACK deliberately not forwarded.
                    ackHeld.complete(null);
                    // No other traffic is expected on this short-lived test connection.
                    try { assertEquals(-1,upstream.getInputStream().read(),"Expected broker EOF"); }
                    catch(SocketException reset) {
                        // A killed broker may reset rather than gracefully close TCP.
                    }
                    return null; // Close client socket, delivering transport loss.
                } catch(Exception | AssertionError e) {
                    ackHeld.completeExceptionally(e); throw e;
                }
            });
            MqttAsyncClient client=new MqttAsyncClient("tcp://127.0.0.1:"+listener.getLocalPort(),
                "ap-loss-"+UUID.randomUUID(),new MemoryPersistence());
            try {
                MqttConnectionOptions options=new MqttConnectionOptions();
                options.setCleanStart(true); options.setAutomaticReconnect(false);
                options.setConnectionTimeout(5); options.setKeepAliveInterval(60);
                IMqttToken connect=client.connect(options); connect.waitForCompletion(10000);
                assertEquals(1,connect.getResponseProperties().getReceiveMaximum().intValue());
                MqttMessage message=new MqttMessage("uncertain-outcome".getBytes(StandardCharsets.UTF_8));
                message.setQos(1); message.setRetained(true);
                Future<IMqttToken> publication=workers.submit(()->AcknowledgedPublisher.publish(client,
                    "diagnostic/ap/"+UUID.randomUUID()+"/loss",message,Duration.ofSeconds(30)));
                ackHeld.get(10,TimeUnit.SECONDS);
                assertFalse(publication.isDone(),"Publication must still be awaiting PUBACK");
                assertEquals(1,client.getInFlightMessageCount());
                verifyBroker(id,port);
                assertFalse(publication.isDone(),"Publication must still be outstanding before kill");
                docker("kill",id);
                assertEquals("false",docker("inspect","--format","{{.State.Running}}",id));
                relay.get(10,TimeUnit.SECONDS);
                ExecutionException failure=assertThrows(ExecutionException.class,
                    ()->publication.get(35,TimeUnit.SECONDS),"Must not report success or hang");
                Throwable cause=failure.getCause();
                if(cause instanceof ExecutionException) {
                    assertInstanceOf(MqttException.class,cause.getCause());
                } else {
                    assertInstanceOf(TimeoutException.class,cause);
                }
                System.out.println("Outstanding publication failed after broker kill: "+cause);
            } finally { client.close(true); }
        } finally {
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(10,TimeUnit.SECONDS),"Test workers did not terminate");
        }
    }
}
