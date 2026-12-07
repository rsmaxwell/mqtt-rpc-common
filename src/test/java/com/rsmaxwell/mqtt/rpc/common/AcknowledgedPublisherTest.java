package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;

import org.eclipse.paho.mqttv5.client.IMqttToken;
import org.eclipse.paho.mqttv5.client.MqttActionListener;
import org.eclipse.paho.mqttv5.common.MqttException;
import org.eclipse.paho.mqttv5.common.MqttMessage;
import org.junit.jupiter.api.Test;

class AcknowledgedPublisherTest {
    private static final Duration WAIT = Duration.ofSeconds(5);

    private static MqttMessage message() {
        MqttMessage message = new MqttMessage(new byte[] { 1 });
        message.setQos(1);
        message.setRetained(true);
        return message;
    }

    private static IMqttToken token(int... codes) {
        return (IMqttToken) Proxy.newProxyInstance(IMqttToken.class.getClassLoader(),
                new Class<?>[] { IMqttToken.class }, (proxy, method, args) -> {
                    if (method.getName().equals("getReasonCodes")) return codes;
                    if (method.getName().equals("isComplete")) return true;
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static IMqttToken publish(AcknowledgedPublisher.Submission submit,
            Duration timeout) throws Exception {
        return AcknowledgedPublisher.publish(submit, "test/topic", message(), timeout);
    }

    @Test void acceptsSuccessAndNoMatchingSubscribers() throws Exception {
        for (int code : new int[] { 0, 16 }) {
            IMqttToken ack = token(code);
            assertSame(ack, publish((t, m, c, l) -> { l.onSuccess(ack); return ack; }, WAIT));
        }
    }

    @Test void completedTokenAloneDoesNotReleaseWaiter() throws Exception {
        IMqttToken ack = token(0);
        CompletableFuture<MqttActionListener> registered = new CompletableFuture<>();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<IMqttToken> result = worker.submit(() -> publish((t, m, c, l) -> {
                registered.complete(l);
                return ack;
            }, WAIT));
            MqttActionListener listener = registered.get(2, TimeUnit.SECONDS);
            assertThrows(TimeoutException.class, () -> result.get(100, TimeUnit.MILLISECONDS));
            listener.onSuccess(ack);
            assertSame(ack, result.get(2, TimeUnit.SECONDS));
        } finally {
            worker.shutdownNow();
        }
    }

    @Test void propagatesImmediateFailure() {
        MqttException failure = new MqttException(32202);
        assertSame(failure, assertThrows(MqttException.class,
                () -> publish((t, m, c, l) -> { throw failure; }, WAIT)));
    }

    @Test void propagatesAsynchronousFailure() {
        MqttException failure = new MqttException(32202);
        ExecutionException result = assertThrows(ExecutionException.class,
                () -> publish((t, m, c, l) -> { l.onFailure(null, failure); return null; }, WAIT));
        assertSame(failure, result.getCause());
    }

    @Test void rejectsNegativeOrMalformedAcknowledgements() {
        for (int[] codes : new int[][] { { 135 }, {}, { 0, 0 }, { 1 }, null }) {
            IMqttToken ack = token(codes);
            assertThrows(IOException.class,
                    () -> publish((t, m, c, l) -> { l.onSuccess(ack); return ack; }, WAIT));
        }
    }

    @Test void timesOutAndAllowsLateCallbackWithoutRetry() {
        AtomicReference<MqttActionListener> listener = new AtomicReference<>();
        assertThrows(TimeoutException.class, () -> publish((t, m, c, l) -> {
            assertTrue(listener.compareAndSet(null, l));
            return token(0);
        }, Duration.ofMillis(50)));
        assertDoesNotThrow(() -> listener.get().onSuccess(token(0)));
    }

    @Test void preservesInterruptDuringWait() throws Exception {
        CompletableFuture<Thread> registered = new CompletableFuture<>();
        ExecutorService worker = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> result = worker.submit(() -> {
                try {
                    publish((t, m, c, l) -> {
                        registered.complete(Thread.currentThread());
                        return token(0);
                    }, WAIT);
                    return false;
                } catch (InterruptedException e) {
                    return Thread.currentThread().isInterrupted();
                }
            });
            registered.get(2, TimeUnit.SECONDS).interrupt();
            assertTrue(result.get(2, TimeUnit.SECONDS));
        } finally {
            worker.shutdownNow();
        }
    }

    @Test void rejectsInvalidInputBeforeSubmission() {
        AcknowledgedPublisher.Submission forbidden = (t, m, c, l) -> {
            fail("Unexpected submission"); return null;
        };
        assertThrows(IllegalArgumentException.class, () -> publish(forbidden, Duration.ZERO));
        MqttMessage invalid = message();
        invalid.setQos(0);
        assertThrows(IllegalArgumentException.class, () -> AcknowledgedPublisher.publish(
                forbidden, "test/topic", invalid, WAIT));
    }
}
