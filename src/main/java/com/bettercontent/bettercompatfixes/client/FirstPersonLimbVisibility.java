package com.bettercontent.bettercompatfixes.client;

import yesman.epicfight.api.client.model.MeshPart;
import yesman.epicfight.client.mesh.HumanoidMesh;

public final class FirstPersonLimbVisibility {
    private FirstPersonLimbVisibility() {}

    public static void withHiddenPlayerModel(final HumanoidMesh mesh, final Runnable originalDraw) {
        MeshVisibilityScope.draw(mesh.getAllParts(), MeshPart::isHidden, MeshPart::setHidden,
                () -> hidePlayerModel(mesh), originalDraw);
    }

    private static void hidePlayerModel(final HumanoidMesh mesh) {
        // This is only called at first-person body draws, never held-item layers.
        mesh.getAllParts().forEach(part -> part.setHidden(true));
    }
}
