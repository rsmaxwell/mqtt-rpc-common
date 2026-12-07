package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.eclipse.paho.mqttv5.client.*;
import org.eclipse.paho.mqttv5.client.persist.MemoryPersistence;
import org.eclipse.paho.mqttv5.common.*;
import org.eclipse.paho.mqttv5.common.packet.MqttProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/** Opt-in tests; run only against the disposable broker started by run.sh. */
@Tag("mqtt-broker")
class AcknowledgedPublisherIntegrationTest {
    private static final Duration WAIT = Duration.ofSeconds(15);
    private static final int COUNT = 11000;
    private static final long ACK_MS = 15000;

    private static String prefix() { return "diagnostic/ap/" + UUID.randomUUID() + "/"; }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static MqttMessage message(byte[] payload) {
        MqttMessage m = new MqttMessage(payload); m.setQos(1); m.setRetained(true); return m;
    }
    @FunctionalInterface interface Arrival { void accept(String topic, MqttMessage msg) throws Exception; }
    private static final class Client implements AutoCloseable {
        final MqttAsyncClient mqtt;
        Client(Arrival arrival) throws Exception {
            int port = Integer.parseInt(System.getProperty("mqtt.test.port", ""));
            assertTrue(port > 0 && port <= 65535, "Run the disposable broker wrapper");
            mqtt = new MqttAsyncClient("tcp://127.0.0.1:" + port,
                "ap-" + UUID.randomUUID(), new MemoryPersistence());
            try {
                mqtt.setCallback(new MqttCallback() {
                    public void disconnected(MqttDisconnectResponse r) {}
                    public void mqttErrorOccurred(MqttException e) {}
                    public void messageArrived(String t, MqttMessage m) throws Exception { arrival.accept(t,m); }
                    public void deliveryComplete(IMqttToken t) {}
                    public void connectComplete(boolean r,String s) {}
                    public void authPacketArrived(int c,MqttProperties p) {}
                });
                MqttConnectionOptions options = new MqttConnectionOptions();
                options.setCleanStart(true); options.setAutomaticReconnect(false); options.setConnectionTimeout(5);
                IMqttToken token = mqtt.connect(options); token.waitForCompletion(ACK_MS);
                assertEquals(1, token.getResponseProperties().getReceiveMaximum().intValue(), "Broker receive maximum");
            } catch (Exception | AssertionError e) {
                try { mqtt.close(true); } catch (Exception suppressed) { e.addSuppressed(suppressed); }
                throw e;
            }
        }
        void subscribe(String filter) throws Exception {
            IMqttToken t = mqtt.subscribe(filter,1); t.waitForCompletion(ACK_MS);
            assertArrayEquals(new int[]{1}, t.getReasonCodes());
        }
        void publish(String topic, byte[] payload) throws Exception {
            AcknowledgedPublisher.publish(mqtt,topic,message(payload),WAIT);
            assertEquals(0,mqtt.getInFlightMessageCount(),"Post-listener in-flight count");
            assertEquals(0,mqtt.getPendingTokens().length,"Post-listener pending tokens");
        }
        @Override public void close() throws Exception {
            try { if (mqtt.isConnected()) mqtt.disconnect().waitForCompletion(ACK_MS); }
            finally { mqtt.close(true); }
        }
    }
    private static void awaitCount(AtomicLong count,long expected) throws InterruptedException {
        long deadline = System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
        while(count.get()<expected && System.nanoTime()<deadline) Thread.sleep(10);
        assertEquals(expected,count.get());
    }
    @Test void sequentialWithSeparateSubscriber() throws Exception {
        String prefix = prefix(); AtomicLong count = new AtomicLong();
        try (Client sub = new Client((t,m)->count.incrementAndGet()); Client pub = new Client((t,m)->{})) {
            sub.subscribe(prefix+"#");
            for(int i=0;i<20000;i++) pub.publish(prefix+i,bytes("synthetic-"+i));
            awaitCount(count,20000);
        }
    }
    @Test void sequentialWithDelayedSelfSubscriber() throws Exception {
        String prefix = prefix(); AtomicLong count = new AtomicLong();
        try(Client pub=new Client((t,m)->{Thread.sleep(25); count.incrementAndGet();})) {
            pub.subscribe(prefix+"#");
            for(int i=0;i<200;i++) pub.publish(prefix+i,bytes("synthetic-"+i));
            awaitCount(count,200);
        }
    }
    private static void verifySnapshot(String prefix,Map<String,String> expected) throws Exception {
        Map<String,String> observed = new ConcurrentHashMap<>();
        Queue<String> bad = new ConcurrentLinkedQueue<>();
        try(Client reader=new Client((t,m)->{
            if(!m.isRetained()) bad.add("Not retained: "+t);
            observed.put(t,new String(m.getPayload(),StandardCharsets.UTF_8));
        })) {
            reader.subscribe(prefix+"#");
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(60);
            while(!observed.keySet().containsAll(expected.keySet()) && System.nanoTime()<deadline) Thread.sleep(10);
            // A bounded observation window for unexpected retained messages;
            // MQTT has no standard end-of-retained-replay notification.
            Thread.sleep(2000);
            assertTrue(bad.isEmpty(),bad::toString);
            assertEquals(expected,observed);
        }
    }
    @Test void retainedReconstructionAndDeletion() throws Exception {
        String prefix=prefix(); Map<String,String> expected=new HashMap<>();
        try(Client pub=new Client((t,m)->{})) {
            for(int i=0;i<COUNT;i++) {
                String topic=prefix+i,value="synthetic-"+i;
                pub.publish(topic,bytes(value)); expected.put(topic,value);
            }
            verifySnapshot(prefix,expected);
            for(int i=0;i<COUNT;i++) pub.publish(prefix+i,new byte[0]);
            // A retained sentinel proves the fresh subscription is operational.
            pub.publish(prefix+"sentinel",bytes("alive"));
            verifySnapshot(prefix,Map.of(prefix+"sentinel","alive"));
        }
    }
    @Test void disconnectedClientRejectsPublication() throws Exception {
        try(Client pub=new Client((t,m)->{})) {
            pub.mqtt.disconnect().waitForCompletion(ACK_MS);
            assertThrows(MqttException.class,()->AcknowledgedPublisher.publish(pub.mqtt,prefix()+"x",message(bytes("x")),WAIT));
        }
    }
    @Test void unauthorizedPublicationRejected() throws Exception {
        try(Client pub=new Client((t,m)->{})) {
            Exception e=assertThrows(Exception.class,()->AcknowledgedPublisher.publish(pub.mqtt,"diagnostic/denied/x",message(bytes("x")),WAIT));
            // Only explicit negative acknowledgement accepted, not timeout or unrelated failure.
            if(e instanceof java.io.IOException) assertTrue(e.getMessage().contains("135"),e.toString());
            else {
                Throwable cause=e instanceof ExecutionException ? e.getCause():e;
                assertInstanceOf(MqttException.class,cause);
                assertEquals(135,((MqttException)cause).getReasonCode());
            }
        }
    }
}
