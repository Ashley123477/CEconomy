package com.ashley.ceconomy.api.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RenderedFloatingItemStack extends RenderedItemStack {

    private final float spinSpeed;
    private final float hoverSpeed;
    private final float hoverHeight;

    private long lastTime;
    private float spin;
    private float hover;

    // Constructor with custom parameters
    public RenderedFloatingItemStack(float spinSpeed, float hoverSpeed, float hoverHeight) {
        this.spinSpeed = spinSpeed;
        this.hoverSpeed = hoverSpeed;
        this.hoverHeight = hoverHeight;
    }

    // Default constructor
    public RenderedFloatingItemStack() {
        this(1.0F, 1.0F, 1.0F);
    }

    // Updates spinning and hovering values
    public void updateSpinningAndFloating() {
        long targetTime = 10L;

        if (System.currentTimeMillis() - this.lastTime >= targetTime) {
            this.lastTime = System.currentTimeMillis();

            // Update spin
            this.spin = (this.spin + this.spinSpeed) % 360.0F;

            // Update hover (sinusoidal movement)
            this.hover = (this.hover + 0.025F * this.hoverSpeed) % ((float) (2 * Math.PI));
        }
    }

    // Apply translations for hovering effect
    public void applyTranslations(PoseStack poseStack) {
        if (!this.getStack().isEmpty()) {
            float hoverOffset = Mth.sin(this.hover) / 5.0F * this.hoverHeight;
            poseStack.translate(0.5, 0.5 + hoverOffset, 0.5);  // Centered on X and Z, hovering on Y
        }
    }

    // Apply spinning rotation around the Y-axis
    public void applyRotations(PoseStack poseStack) {
        if (!this.getStack().isEmpty()) {
            Quaternionf rotation = new Quaternionf().rotationY((float) Math.toRadians(this.spin));
            poseStack.mulPose(rotation);
        }
    }
}
