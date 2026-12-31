package createzoetrope.client;

import com.zurrtum.create.client.catnip.animation.AnimationTickHolder;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

/**
 * The time that drums turn by. It follows the world's own time, so that every player sees the frame that a comparator
 * reads from a lens.
 */
final class DrumClock {
    /**
     * How many ticks it may be off. The server only sends the world's time once a second, and it rarely arrives right on
     * time: without some room, the drums would twitch every time.
     */
    private static final int ROOM = 3;

    /** From the game's own ticks, which run smoothly, to the world's time. */
    private static long offset;

    private DrumClock() {
    }

    static double time(Level level) {
        // Ponder has a level of its own, and a time of its own to go with it
        if (level != Minecraft.getInstance().level)
            return AnimationTickHolder.getRenderTime(level);
        // Stopped with /tick freeze
        if (!level.tickRateManager().runsNormally())
            return level.getGameTime();
        int ticks = AnimationTickHolder.getTicks();
        offset = follow(offset, level.getGameTime() - ticks);
        return offset + ticks + (double) AnimationTickHolder.getPartialTicks();
    }

    private static long follow(long offset, long exact) {
        return Math.abs(exact - offset) > ROOM ? exact : offset;
    }
}
