package com.rsmaxwell.mqtt.rpc.common;

import java.io.IOException;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.paho.mqttv5.client.IMqttToken;
import org.eclipse.paho.mqttv5.client.MqttActionListener;
import org.eclipse.paho.mqttv5.client.MqttAsyncClient;
import org.eclipse.paho.mqttv5.common.MqttException;
import org.eclipse.paho.mqttv5.common.MqttMessage;

/**
 * Sequential QoS 1 publication using Paho's action completion notification.
 * In Paho MQTT v5 1.2.5, waitForCompletion may return before in-flight
 * accounting is released. The action listener runs after that cleanup.
 * Revalidate this ordering when upgrading Paho (0076-DEF).
 *
 * <p>Call from an application worker, never a Paho callback thread (including
 * callbacks on another client if they depend on this operation). Callers must
 * serialize publications if they require sequential operation; this utility
 * does not impose a client-wide concurrency limit.
 *
 * <p>Timeout or interruption leaves the delivery outcome uncertain. Neither
 * cancels the MQTT operation nor triggers a retry. The caller must handle
 * recovery rather than blindly continuing the publication sequence.
 */
public final class AcknowledgedPublisher {
    private AcknowledgedPublisher() { }

    /**
     * Publish a QoS 1 message and await the action listener and a successful
     * PUBACK (Success or No matching subscribers). The timeout bounds the
     * callback wait, not the synchronous Paho publish invocation itself.
     */
    public static IMqttToken publish(MqttAsyncClient client, String topic,
            MqttMessage message, Duration timeout)
            throws MqttException, InterruptedException, TimeoutException,
            ExecutionException, IOException {
        Objects.requireNonNull(client, "client");
        return publish(client::publish, topic, message, timeout);
    }

    // Package-private seam for deterministic tests without a running broker.
    @FunctionalInterface
    interface Submission {
        IMqttToken publish(String topic, MqttMessage message, Object context,
                MqttActionListener listener) throws MqttException;
    }

    static IMqttToken publish(Submission submission, String topic,
            MqttMessage message, Duration timeout)
            throws MqttException, InterruptedException, TimeoutException,
            ExecutionException, IOException {
        Objects.requireNonNull(submission, "submission");
        Objects.requireNonNull(topic, "topic");
        Objects.requireNonNull(message, "message");
        long nanos = Objects.requireNonNull(timeout, "timeout").toNanos();
        if (nanos <= 0) {
            throw new IllegalArgumentException("timeout must be positive");
        }
        if (message.getQos() != 1) {
            throw new IllegalArgumentException("Only QoS 1 is supported");
        }
        if (Thread.currentThread().isInterrupted()) {
            throw new InterruptedException("Interrupted before MQTT publication");
        }
        CompletableFuture<IMqttToken> completion = new CompletableFuture<>();
        submission.publish(topic, message, null, new MqttActionListener() {
            @Override
            public void onSuccess(IMqttToken token) {
                completion.complete(token);
            }

            @Override
            public void onFailure(IMqttToken token, Throwable failure) {
                completion.completeExceptionally(failure != null ? failure
                        : new IllegalStateException("MQTT action failed without a cause"));
            }
        });
        IMqttToken token;
        try {
            token = completion.get(nanos, TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw e;
        }
        if (token == null) {
            throw new IOException("MQTT action completed without a token");
        }
        int[] codes = token.getReasonCodes();
        if (codes == null || codes.length != 1
                || (codes[0] != 0 && codes[0] != 16)) {
            throw new IOException("Unexpected QoS 1 PUBACK reason codes: "
                    + java.util.Arrays.toString(codes));
        }
        return token;
    }
}
