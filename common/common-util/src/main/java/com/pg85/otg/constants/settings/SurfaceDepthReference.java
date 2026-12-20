package com.pg85.otg.constants.settings;

/** What an underground biome's MinSurfaceDepth and MaxSurfaceDepth are measured from in Climate placement. */
public enum SurfaceDepthReference {
    /** Blocks below OTG's solid surface. */
    SolidSurface,
    /** Vanilla's depth parameter: the Y gradient plus vanilla's terrain offset for the column, 128 blocks = 1. */
    Vanilla
}
