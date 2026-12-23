package com.necrozd.client.event;

import net.minecraft.client.MinecraftClient;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Typed client-thread event bus. Dispatch reads a stable, priority-ordered array;
 * subscription changes never mutate the array currently being dispatched.
 */
public final class ClientEventBus {
    public interface Cancellable {
        boolean isCancelled();
        void cancel();
    }

    @FunctionalInterface
    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    public static final class ClientTick implements Cancellable {
        private MinecraftClient client;
        private boolean cancelled;

        public ClientTick(MinecraftClient client) {
            this.client = Objects.requireNonNull(client, "client");
        }

        private void prepare(MinecraftClient client) {
            this.client = client;
            this.cancelled = false;
        }

        public MinecraftClient client() {
            return client;
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }

        @Override
        public void cancel() {
            cancelled = true;
        }
    }

    private record TickListener(Object owner, int priority, long sequence,
                                Consumer<ClientTick> consumer) {
    }

    private volatile TickListener[] tickListeners = new TickListener[0];
    private long nextSequence;
    private volatile ClientTick reusableTickEvent;

    public Subscription subscribeClientTick(Consumer<ClientTick> listener) {
        return subscribeClientTick(null, 0, listener);
    }

    /** Owner-bound listeners are removed automatically when their module is disabled. */
    public synchronized Subscription subscribeClientTick(Object owner, int priority,
                                                           Consumer<ClientTick> listener) {
        Objects.requireNonNull(listener, "listener");
        TickListener entry = new TickListener(owner, priority, nextSequence++, listener);
        TickListener[] next = Arrays.copyOf(tickListeners, tickListeners.length + 1);
        next[next.length - 1] = entry;
        Arrays.sort(next, (left, right) -> {
            int byPriority = Integer.compare(right.priority(), left.priority());
            return byPriority != 0 ? byPriority : Long.compare(left.sequence(), right.sequence());
        });
        tickListeners = next;
        return () -> remove(entry);
    }

    public void unsubscribeClientTick(Consumer<ClientTick> listener) {
        if (listener == null) return;
        synchronized (this) {
            TickListener[] current = tickListeners;
            TickListener[] next = Arrays.stream(current)
                    .filter(entry -> entry.consumer() != listener)
                    .toArray(TickListener[]::new);
            tickListeners = next;
        }
    }

    public synchronized void unsubscribeOwner(Object owner) {
        if (owner == null) return;
        TickListener[] current = tickListeners;
        tickListeners = Arrays.stream(current)
                .filter(entry -> entry.owner() != owner)
                .toArray(TickListener[]::new);
    }

    private synchronized void remove(TickListener target) {
        TickListener[] current = tickListeners;
        tickListeners = Arrays.stream(current)
                .filter(entry -> entry != target)
                .toArray(TickListener[]::new);
    }

    /** Reuses one mutable event instance to keep the client tick dispatch allocation-free. */
    public void postClientTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        ClientTick event = reusableTickEvent;
        if (event == null) {
            synchronized (this) {
                event = reusableTickEvent;
                if (event == null) reusableTickEvent = event = new ClientTick(client);
            }
        }
        event.prepare(client);
        post(event);
    }

    public void post(ClientTick event) {
        if (event == null) return;
        MinecraftClient client = event.client();
        if (client.player == null || client.world == null) return;
        for (TickListener listener : tickListeners) {
            try {
                listener.consumer().accept(event);
            } catch (RuntimeException exception) {
                org.slf4j.LoggerFactory.getLogger("necrozd/events")
                        .error("Client tick event listener failed.", exception);
            }
            if (event.isCancelled()) break;
        }
    }

    public synchronized void clear() {
        tickListeners = new TickListener[0];
        reusableTickEvent = null;
    }

    public int clientTickListenerCount() {
        return tickListeners.length;
    }
}
