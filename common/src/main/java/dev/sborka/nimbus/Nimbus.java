package dev.sborka.nimbus;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared mod id and logger; loader entry points live in the loader modules. */
public final class Nimbus {
    public static final String MOD_ID = "nimbus";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private Nimbus() {}
}
