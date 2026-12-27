package io.github.jmcjm.bte.customobject.structures.bo4.smoothing;

import io.github.jmcjm.bte.customobject.structures.bo4.BO4CustomStructureCoordinate;

record BlockCoordsAndNeighbours(BO4CustomStructureCoordinate bO3, int blockX, short blockY, int blockZ,
								boolean smoothInDirection1, boolean smoothInDirection2, boolean smoothInDirection3,
								boolean smoothInDirection4) {
}