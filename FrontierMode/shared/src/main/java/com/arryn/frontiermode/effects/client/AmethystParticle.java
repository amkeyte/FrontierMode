package com.arryn.frontiermode.effects.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * {@code frontiermode:amethyst}, the one particle for everything purple that means a Keeper
 * (wiki/frontiermode/architecture/effects.md § A shared amethyst particle). It moves as vanilla's dust does at scale 1,
 * which its consumers are tuned to: no gravity, so with no speed it stays where it was put.
 */
public final class AmethystParticle extends TextureSheetParticle {

    // For tuning by eye. The quad, as a share of a particle's default.
    private static final float SIZE = 0.75F;
    // A life of BASE_LIFE_TICKS divided by a draw from 0.2 to 1: 8 to 40 ticks.
    private static final double BASE_LIFE_TICKS = 8.0D;
    // How fast it grows in: 32 means over the first thirty-second of its life.
    private static final float GROW_IN = 32.0F;
    // The frames are vanilla's grey dust, so the tint is amethyst. Frames in their own colour take white.
    private static final float TINT_RED = 0.65F;
    private static final float TINT_GREEN = 0.45F;
    private static final float TINT_BLUE = 0.9F;

    private static final float FRICTION = 0.96F;
    // The share of its starting speed a particle keeps.
    private static final double SPEED_KEPT = 0.1D;

    private final SpriteSet sprites;

    private AmethystParticle(ClientLevel level, double x, double y, double z,
                             double xSpeed, double ySpeed, double zSpeed, SpriteSet sprites) {
        super(level, x, y, z, xSpeed, ySpeed, zSpeed);
        this.friction = FRICTION;
        this.speedUpWhenYMotionIsBlocked = true;
        this.sprites = sprites;
        this.xd *= SPEED_KEPT;
        this.yd *= SPEED_KEPT;
        this.zd *= SPEED_KEPT;
        float shade = this.random.nextFloat() * 0.4F + 0.6F;
        this.rCol = shaded(TINT_RED, shade);
        this.gCol = shaded(TINT_GREEN, shade);
        this.bCol = shaded(TINT_BLUE, shade);
        this.quadSize *= SIZE;
        this.lifetime = Math.max((int) (BASE_LIFE_TICKS / (this.random.nextDouble() * 0.8D + 0.2D)), 1);
        this.setSpriteFromAge(sprites);
    }

    // One channel of one particle's colour, a random shade of the tint as dust varies.
    private float shaded(float channel, float shade) {
        return (this.random.nextFloat() * 0.2F + 0.8F) * channel * shade;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    public float getQuadSize(float partialTick) {
        return this.quadSize * Mth.clamp((this.age + partialTick) / this.lifetime * GROW_IN, 0.0F, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
    }

    /** What each line's client setup registers for {@code frontiermode:amethyst}. */
    public static final class Provider implements ParticleProvider<SimpleParticleType> {

        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double xSpeed, double ySpeed, double zSpeed) {
            return new AmethystParticle(level, x, y, z, xSpeed, ySpeed, zSpeed, sprites);
        }
    }
}
