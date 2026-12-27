package io.github.jmcjm.bte.constants.settings;

/** What an underground biome's MinSurfaceDepth and MaxSurfaceDepth are measured from in Climate placement. */
public enum SurfaceDepthReference {
    /** Blocks below BTE's solid surface. */
    SolidSurface,
    /** Vanilla's depth parameter: the Y gradient plus vanilla's terrain offset for the column, 128 blocks = 1. */
    Vanilla
}
