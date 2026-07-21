package com.pg85.otg.customobject.structures;

import com.pg85.otg.util.ChunkCoordinate;
import java.util.*;

/**
 * Represents a collection of all {@link CustomObject}s in a structure. It is
 * calculated by finding the branches of one object, then finding the branches
 * of those branches, etc., until
 * {@link CustomObject#getMaxBranchDepth()} is reached.
 *
 */
public abstract class CustomStructure
{
	// The origin BO3 for this branching structure
	public CustomStructureCoordinate start;
	
	public final EntitiesManager entitiesManager = new EntitiesManager();
	
	protected Map<ChunkCoordinate, Set<CustomStructureCoordinate>> objectsToSpawn;
	protected Random random;
	
	protected CustomStructure() { }
	
	@Override
	public boolean equals(Object other)
	{
		return 
			other != null &&
			(
				this == other ||
				(
					other instanceof CustomStructure &&
					this.start != null &&
					((CustomStructure)other).start != null &&
					((CustomStructure)other).start.bo3Name.equals(this.start.bo3Name) &&
					((CustomStructure)other).start.getX() == this.start.getX() &&
					((CustomStructure)other).start.getY() == this.start.getY() &&
					((CustomStructure)other).start.getZ() == this.start.getZ()
				)
			)
		;
	}
	
	@Override
	public int hashCode()
	{
		// Structures without a start (bo3's that only add spawners/particles/moddata) are saved
		// under the name "NULL" and only ever equal themselves, so hash them by identity.
		// Reading start.bo3Name here would throw, which is what the save path used to do.
		if(this.start == null)
		{
			return System.identityHashCode(this);
		}

		// The coordinates are int/short. The "v ^ (v >>> 32)" idiom belongs to long fields; on an
		// int the shift distance is masked to 0, so it computed v ^ v == 0 and the position
		// contributed nothing at all - every structure sharing a bo3 name landed in one bucket.
		final int prime = 31;
		int result = 1;
		result = prime * result + ((this.start.bo3Name == null) ? 0 : this.start.bo3Name.hashCode());
		result = prime * result + this.start.getX();
		result = prime * result + this.start.getY();
		result = prime * result + this.start.getZ();
		return result;
	}
}
