package com.zottaks.clashcraft.client;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * Wraps a positional {@link SoundInstance} during RTS mode so that volume is computed smoothly
 * relative to the active Town Hall (never dropped by vanilla SoundEngine's 16-block cutoff around
 * the player's body or pulled-back orthographic camera).
 * Importantly, {@code delegate.getVolume()} is never read until after {@link #resolve(SoundManager)}.
 */
public final class ScaledSoundInstance implements SoundInstance {
    private final SoundInstance delegate;
    private final float volumeScale;

    public ScaledSoundInstance(SoundInstance delegate, float volumeScale) {
        this.delegate = delegate;
        this.volumeScale = volumeScale;
    }

    @Override
    public ResourceLocation getLocation() {
        return delegate.getLocation();
    }

    @Nullable
    @Override
    public WeighedSoundEvents resolve(SoundManager manager) {
        return delegate.resolve(manager);
    }

    @Override
    public Sound getSound() {
        return delegate.getSound();
    }

    @Override
    public SoundSource getSource() {
        return delegate.getSource();
    }

    @Override
    public boolean isLooping() {
        return delegate.isLooping();
    }

    @Override
    public boolean isRelative() {
        return true;
    }

    @Override
    public int getDelay() {
        return delegate.getDelay();
    }

    @Override
    public float getVolume() {
        return Math.max(0.01F, delegate.getVolume() * volumeScale);
    }

    @Override
    public float getPitch() {
        return delegate.getPitch();
    }

    @Override
    public double getX() {
        return 0.0;
    }

    @Override
    public double getY() {
        return 0.0;
    }

    @Override
    public double getZ() {
        return 0.0;
    }

    @Override
    public Attenuation getAttenuation() {
        return Attenuation.NONE;
    }

    @Override
    public boolean canStartSilent() {
        return delegate.canStartSilent();
    }

    @Override
    public boolean canPlaySound() {
        return delegate.canPlaySound();
    }
}
