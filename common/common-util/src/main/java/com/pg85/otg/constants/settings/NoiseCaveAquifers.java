package com.pg85.otg.constants.settings;

/** What fills the space that noise caves carve out of OTG's terrain. */
public enum NoiseCaveAquifers {
    /** Plain air: noise caves stay dry. */
    None,
    /** Vanilla's aquifer decides per block: air, water pockets at their own levels, barriers of rock between them, lava below Y -54. */
    Vanilla
}
