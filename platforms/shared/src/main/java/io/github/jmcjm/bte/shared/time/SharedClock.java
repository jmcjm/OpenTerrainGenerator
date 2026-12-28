package io.github.jmcjm.bte.shared.time;

import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.clock.ClockState;
import net.minecraft.world.clock.ServerClockManager;

/** The one clock of a time group. It stands in the clock managers of all its dimensions, and each of them ticks it. */
final class SharedClock extends ServerClockManager.ServerClockInstance {

    private final MinecraftServer server;
    private int lastTick;
    private ClockState known;
    private boolean changed;

    SharedClock(MinecraftServer server, ClockState state) {
        this.server = server;
        this.lastTick = server.getTickCount();
        this.known = state;
        loadFrom(state);
    }

    @Override
    public void tick() {
        tick(true);
    }

    /** NeoForge calls this method instead of the one above, also when the time stands still. */
    public void tick(boolean advances) {
        if (!advances || this.lastTick == this.server.getTickCount()) return;
        this.lastTick = this.server.getTickCount();
        ClockState now = packState();
        this.changed |= !now.equals(this.known);
        if (!now.paused()) {
            float ticks = now.partialTick() + now.rate();
            int full = Mth.floor(ticks);
            loadFrom(new ClockState(now.totalTicks() + full, ticks - full, now.rate(), false));
        }
        this.known = packState();
    }

    /** Whether something other than the passing of time has changed the clock since the last call: a command or a night slept through. */
    boolean takeChange() {
        ClockState now = packState();
        boolean result = this.changed || !now.equals(this.known);
        this.changed = false;
        this.known = now;
        return result;
    }
}
