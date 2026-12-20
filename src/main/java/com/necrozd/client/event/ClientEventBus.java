package com.necrozd.client.event;

import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Minimal client-thread event bus. Listener failures are isolated from the dispatch loop. */
public final class ClientEventBus {
    private static final Logger LOGGER = LoggerFactory.getLogger("necrozd/events");
    private final CopyOnWriteArrayList<Consumer<ClientTick>> tickListeners = new CopyOnWriteArrayList<>();

    public record ClientTick(MinecraftClient client) {
        public ClientTick { Objects.requireNonNull(client, "client"); }
    }

    public void subscribeClientTick(Consumer<ClientTick> listener) {
        tickListeners.addIfAbsent(Objects.requireNonNull(listener, "listener"));
    }

    public void unsubscribeClientTick(Consumer<ClientTick> listener) {
        tickListeners.remove(listener);
    }

    public void post(ClientTick event) {
        if (event == null) return;
        MinecraftClient client = event.client();
        if (client.player == null || client.world == null) return;
        for (Consumer<ClientTick> listener : tickListeners) {
            try {
                listener.accept(event);
            } catch (RuntimeException exception) {
                LOGGER.error("Client tick event listener failed; remaining listeners will continue.", exception);
            }
        }
    }

    public void clear() {
        tickListeners.clear();
    }

    public int clientTickListenerCount() { return tickListeners.size(); }
}
