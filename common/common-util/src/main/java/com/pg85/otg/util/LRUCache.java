package com.pg85.otg.util;

import java.util.LinkedHashMap;
import java.util.Map;

/** LRU cache: past maxSize the least recently accessed entry is evicted (FifoMap evicts the oldest). */
public class LRUCache<K, V> extends LinkedHashMap<K, V>
{
	private static final long serialVersionUID = 1L;
	private final int maxSize;

	public LRUCache(int maxSize)
	{
		// accessOrder=true makes LinkedHashMap reorder on access (LRU behavior)
		super(maxSize + 1, 0.75f, true);
		this.maxSize = maxSize;
	}

	@Override
	protected boolean removeEldestEntry(Map.Entry<K, V> eldest)
	{
		return size() > maxSize;
	}
}
