package com.zottaks.clashcraft.client;

import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import org.jetbrains.annotations.Nullable;

/**
 * Wraps a {@link SoundInstance} to scale its volume safely (never reading {@code delegate.getVolume()}
 * until after {@link #resolve(SoundManager)}).
 * When {@code positional} is {@code false} (RTS mode), plays with {@link Attenuation#NONE} so sounds
 * inside the village/battle border aren't clipped by vanilla's 16-block cutoff around the player's body.
 * When {@code positional} is {@code true} (on foot inside the village), preserves 3D attenuation and position.
 */
public final class ScaledSoundInstance implements SoundInstance {
    private final SoundInstance delegate;
    private final float volumeScale;
    private final boolean positional;

    public ScaledSoundInstance(SoundInstance delegate, float volumeScale) {
        this(delegate, volumeScale, false);
    }

    public ScaledSoundInstance(SoundInstance delegate, float volumeScale, boolean positional) {
        this.delegate = delegate;
        this.volumeScale = volumeScale;
        this.positional = positional;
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
        return positional ? delegate.isRelative() : true;
    }

    @Override
    public int getDelay() {
        return delegate.getDelay();
    }

    @Override
    public float getVolume() {
        return Math.max(0.005F, delegate.getVolume() * volumeScale);
    }

    @Override
    public float getPitch() {
        return delegate.getPitch();
    }

    @Override
    public double getX() {
        return positional ? delegate.getX() : 0.0;
    }

    @Override
    public double getY() {
        return positional ? delegate.getY() : 0.0;
    }

    @Override
    public double getZ() {
        return positional ? delegate.getZ() : 0.0;
    }

    @Override
    public Attenuation getAttenuation() {
        return positional ? delegate.getAttenuation() : Attenuation.NONE;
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
