package com.goodcontent.crossmodfixes.compat.epicfight;

import java.util.List;
import yesman.epicfight.api.animation.AnimationManager.AnimationAccessor;
import yesman.epicfight.api.animation.AnimationVariables;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.api.asset.AssetAccessor;

/** Epic Fight removes independent animation variables on native end, including interrupted links. */
public final class StyleAttackPlayback {
    private static final AnimationVariables.IndependentAnimationVariableKey<Boolean> USED_STYLE =
            AnimationVariables.independent(animator -> false, true);

    private StyleAttackPlayback() {}

    public static void record(AnimationVariables variables, AssetAccessor<? extends StaticAnimation> played,
                              AssetAccessor<? extends StaticAnimation> active,
                              List<AnimationAccessor<? extends AttackAnimation>> alternate) {
        if (played == active && alternate != null && alternate.stream().anyMatch(motion -> motion == played)) {
            variables.put(USED_STYLE, played, true);
        }
    }

    public static void clear(AnimationVariables variables, AssetAccessor<? extends StaticAnimation> played) {
        variables.remove(USED_STYLE, played);
    }

    static boolean confirmed(AnimationVariables variables, AssetAccessor<? extends StaticAnimation> motion,
                             AssetAccessor<? extends StaticAnimation> active) {
        return motion == active && variables.get(USED_STYLE, motion).orElse(false);
    }
}
