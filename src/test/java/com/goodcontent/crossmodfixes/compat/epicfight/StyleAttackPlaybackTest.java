package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.AnimationVariables;
import yesman.epicfight.api.animation.types.AttackAnimation;

import static org.junit.jupiter.api.Assertions.*;

class StyleAttackPlaybackTest {
    private record Motion(ResourceLocation registryName) implements AnimationAccessor<AttackAnimation> {
        @Override public int id() { return 0; }
        @Override public boolean inRegistry() { return true; }
        @Override public AttackAnimation get() { throw new AssertionError("No animation construction in a unit test"); }
    }

    @Test void onlyActualAlternatePlaybackCanOverrideTheCollider() {
        var clip = new Motion(new ResourceLocation("test", "shared_clip"));
        var equalName = new Motion(clip.registryName());
        var different = new Motion(new ResourceLocation("test", "different"));
        var vars = new AnimationVariables(null);
        // Restored data knows this clip but the whole alternate could not be resolved.
        StyleAttackPlayback.record(vars, clip, clip, List.of());
        assertFalse(StyleAttackPlayback.confirmed(vars, clip, clip));
        StyleAttackPlayback.record(vars, clip, different, List.of(clip));
        assertFalse(StyleAttackPlayback.confirmed(vars, clip, clip));
        StyleAttackPlayback.record(vars, clip, clip, List.of(equalName));
        assertFalse(StyleAttackPlayback.confirmed(vars, clip, clip));
        StyleAttackPlayback.record(vars, clip, clip, List.of(clip));
        assertTrue(StyleAttackPlayback.confirmed(vars, clip, clip));
        assertFalse(StyleAttackPlayback.confirmed(vars, clip, different));
        assertFalse(StyleAttackPlayback.confirmed(new AnimationVariables(null), clip, clip));
        vars.removeAll(clip); // Pinned Epic Fight does this at StaticAnimation.end.
        assertFalse(StyleAttackPlayback.confirmed(vars, clip, clip));
        StyleAttackPlayback.record(vars, clip, clip, List.of(clip));
        StyleAttackPlayback.clear(vars, clip); // Basic attack begins a new playback of the same clip.
        StyleAttackPlayback.record(vars, clip, clip, null);
        assertFalse(StyleAttackPlayback.confirmed(vars, clip, clip));
    }
}
