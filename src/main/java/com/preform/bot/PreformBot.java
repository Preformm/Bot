package com.preform.bot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;

/** The Preform Bot brain: moves a player-shaped mannequin every tick. */
public class PreformBot implements ModInitializer {
    private enum State { FIGHT, FLEE, TOWER, EAT }

    private static final class Bot {
        State state = State.FIGHT;
        int timer, cooldown, strafeTimer, retreat, apples, height;
        int strafe = 1;
        BlockPos base;
        ItemStack weapon = ItemStack.EMPTY;
        final List<BlockPos> placed = new ArrayList<>();
    }

    private final Map<UUID, Bot> bots = new HashMap<>();
    private final Random random = new Random();

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        int diff = score(server, "#diff", 2);
        int kit = score(server, "#kit", 1);
        for (ServerLevel level : server.getAllLevels()) {
            List<LivingEntity> found = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof LivingEntity living && e.getCustomName() != null
                        && e.getCustomName().getString().equals("Preform Bot")) {
                    found.add(living);
                }
            }
            for (LivingEntity self : found) {
                if (self.isAlive()) {
                    think(level, self, diff, kit);
                } else {
                    Bot dead = bots.remove(self.getUUID());
                    if (dead != null) clearTower(level, dead);
                }
            }
        }
    }

    private int score(MinecraftServer server, String name, int fallback) {
        Objective objective = server.getScoreboard().getObjective("pb");
        if (objective == null) return fallback;
        int value = server.getScoreboard()
                .getOrCreatePlayerScore(ScoreHolder.forNameOnly(name), objective).get();
        return value == 0 ? fallback : value;
    }

    private void think(ServerLevel level, LivingEntity self, int diff, int kit) {
        int d = Math.max(0, Math.min(3, diff - 1));
        Bot bot = bots.computeIfAbsent(self.getUUID(), id -> {
            Bot b = new Bot();
            b.apples = new int[] {1, 2, 4, 6}[d];
            return b;
        });

        ServerPlayer target = null;
        double best = 64;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) continue;
            double distance = self.distanceTo(p);
            if (distance < best) {
                best = distance;
                target = p;
            }
        }
        if (target == null) return;

        double speed = new double[] {0.17, 0.22, 0.26, 0.29}[d];
        double dx = target.getX() - self.getX();
        double dz = target.getZ() - self.getZ();
        double flat = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
        double fx = dx / flat;
        double fz = dz / flat;
        if (bot.cooldown > 0) bot.cooldown--;

        // Start healing when low. Sumo has no healing.
        if (bot.state == State.FIGHT && kit != 5 && self.getHealth() <= 8 && bot.apples > 0) {
            bot.weapon = self.getItemBySlot(EquipmentSlot.MAINHAND).copy();
            boolean tower = d >= 1 && self.onGround() && random.nextBoolean();
            if (tower) {
                bot.state = State.TOWER;
                bot.base = self.blockPosition();
                bot.height = 0;
                bot.timer = 60;
                self.teleportTo(bot.base.getX() + 0.5, self.getY(), bot.base.getZ() + 0.5);
                self.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COBBLESTONE));
            } else {
                bot.state = State.FLEE;
                bot.timer = 30;
            }
        }

        switch (bot.state) {
            case FLEE -> {
                face(self, -fx, -fz);
                walk(self, -fx * speed * 1.15, -fz * speed * 1.15);
                if (--bot.timer <= 0 || flat > 9) startEating(self, bot);
            }
            case TOWER -> {
                face(self, fx, fz);
                walk(self, 0, 0);
                if (self.onGround() && bot.height < 4) jump(self);
                if (bot.height < 4 && self.getY() >= bot.base.getY() + 1.0
                        && level.getBlockState(bot.base).canBeReplaced()) {
                    level.setBlockAndUpdate(bot.base, Blocks.COBBLESTONE.defaultBlockState());
                    self.swing(InteractionHand.MAIN_HAND, self.getMainHandItem().getAttackAnimation(), true);
                    bot.placed.add(bot.base);
                    bot.base = bot.base.above();
                    bot.height++;
                }
                if (bot.height >= 4 && self.onGround() || --bot.timer <= 0) startEating(self, bot);
            }
            case EAT -> {
                face(self, fx, fz);
                double back = bot.placed.isEmpty() ? speed * 0.4 : 0;
                walk(self, -fx * back, -fz * back);
                if (bot.timer % 4 == 0) self.swing(InteractionHand.MAIN_HAND, self.getMainHandItem().getAttackAnimation(), true);
                if (--bot.timer <= 0) {
                    bot.apples--;
                    self.setHealth(Math.min(self.getMaxHealth(), self.getHealth() + 10));
                    self.setItemSlot(EquipmentSlot.MAINHAND, bot.weapon);
                    clearTower(level, bot);
                    bot.state = State.FIGHT;
                }
            }
            case FIGHT -> fight(level, self, target, bot, d, kit, speed, flat, fx, fz);
        }
    }

    private void fight(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                       int d, int kit, double speed, double flat, double fx, double fz) {
        face(self, fx, fz);
        double pitch = -Math.toDegrees(Math.atan2(target.getEyeY() - self.getEyeY(), flat));
        self.setXRot((float) pitch);

        if (--bot.strafeTimer <= 0) {
            bot.strafe = random.nextBoolean() ? 1 : -1;
            bot.strafeTimer = 8 + random.nextInt(16);
        }

        double forward;
        double side = 0;
        if (bot.retreat > 0) {
            // W-tap: step back for a moment after a hit, then sprint in again
            bot.retreat--;
            forward = -0.5;
        } else if (flat > 3.2) {
            forward = 1.0;
        } else {
            forward = flat < 2.0 ? -0.4 : 0.35;
            side = d >= 1 ? 0.7 * bot.strafe : 0;
        }
        self.setSprinting(forward > 0.9);
        walk(self, (fx * forward - fz * side) * speed, (fz * forward + fx * side) * speed);

        // jump over blocks, and jump for critical hits on Hard and Preform
        if (self.onGround() && (self.horizontalCollision
                || (d >= 2 && bot.cooldown == 6 && flat < 3.5))) {
            jump(self);
        }

        double reach = new double[] {2.6, 2.9, 3.0, 3.1}[d];
        boolean inReach = self.distanceTo(target) <= reach && self.hasLineOfSight(target);
        if (bot.cooldown == 0 && inReach) {
            float damage = kit == 5 ? 1.0f : new float[] {4f, 5f, 6f, 7f}[d];
            boolean crit = !self.onGround() && self.getDeltaMovement().y < 0;
            if (crit) damage *= 1.5f;
            self.swing(InteractionHand.MAIN_HAND, self.getMainHandItem().getAttackAnimation(), true);
            if (target.hurtServer(level, level.damageSources().mobAttack(self), damage)) {
                bot.retreat = d >= 2 ? 3 : 0;
            }
            bot.cooldown = new int[] {20, 14, 12, 11}[d];
        }
    }

    private void startEating(LivingEntity self, Bot bot) {
        bot.state = State.EAT;
        bot.timer = 32;
        self.setSprinting(false);
        self.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_APPLE));
    }

    private void clearTower(ServerLevel level, Bot bot) {
        for (BlockPos pos : bot.placed) {
            if (level.getBlockState(pos).is(Blocks.COBBLESTONE)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
        bot.placed.clear();
    }

    private void face(LivingEntity self, double x, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(-x, z));
        self.setYRot(yaw);
        self.setYHeadRot(yaw);
        self.setYBodyRot(yaw);
    }

    private void walk(LivingEntity self, double x, double z) {
        if (self.hurtTime > 5) return; // let knockback happen
        Vec3 v = self.getDeltaMovement();
        self.setDeltaMovement(x, v.y, z);
    }

    private void jump(LivingEntity self) {
        Vec3 v = self.getDeltaMovement();
        self.setDeltaMovement(v.x, 0.42, v.z);
    }
}
