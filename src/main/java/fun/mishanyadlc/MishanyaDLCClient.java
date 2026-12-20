package fun.mishanyadlc;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MishanyaDLCClient implements ClientModInitializer {

    public static final String MOD_ID = "mishanyadlc";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitializeClient() {
        LOGGER.info("MishanyaDLC client skeleton initialized");
    }
}