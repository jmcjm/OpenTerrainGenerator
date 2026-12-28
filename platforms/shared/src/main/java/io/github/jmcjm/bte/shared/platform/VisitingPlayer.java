package io.github.jmcjm.bte.shared.platform;

import org.jspecify.annotations.Nullable;

/** A player whose save names the dimension that {@code PlayerVisits} handled last. */
public interface VisitingPlayer {

    @Nullable String bte$visitedDimension();

    void bte$setVisitedDimension(String dimension);
}
