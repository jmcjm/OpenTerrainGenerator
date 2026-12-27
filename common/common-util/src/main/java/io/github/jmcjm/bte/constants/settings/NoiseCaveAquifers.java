package io.github.jmcjm.bte.constants.settings;

/** What fills the space that noise caves, vanilla's cave carvers and ravines carve out of BTE's terrain. */
public enum NoiseCaveAquifers {
    /** Plain air: caves stay dry. Carvers and ravines keep vanilla's lava below Y -54. */
    None,
    /** Vanilla's aquifer decides per block: air, water pockets at their own levels, barriers of rock between them, lava below Y -54. */
    Vanilla
}
