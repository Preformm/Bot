package com.preform.bot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;

/** Bot brain. Difficulty index d: 0 Easy, 1 Balanced, 2 Preform. */
public class PreformBot implements ModInitializer {
    private enum State { FIGHT, FLEE, TOWER, EAT }

    private static final class Bot {
        State state = State.FIGHT;
        int d = -1, apples, timer, cooldown, stun, strafeTimer, retreat, height;
        int strafe = 1;
        BlockPos base;
        final List<BlockPos> tower = new ArrayList<>();
        boolean smashing;
        int airTicks;
        double apex;
        int draw;
        int lastHurt, stuck, climbHeight, bridgeWait, noMove, hopeless;
        double markX, markZ;
        boolean climbing;
        BlockPos climbBase;
        final Map<BlockPos, Integer> planks = new HashMap<>();
        int crystalStep, crystalTimer, crystalCooldown;
        BlockPos obsidian;
    }

    private final Map<UUID, Bot> bots = new HashMap<>();
    private final Random random = new Random();

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        int d = Math.max(0, Math.min(3, score(server, "#diff", 2) - 1));
        int kit = score(server, "#kit", 1);
        boolean pvp = score(server, "#pvp", 1) == 2;
        boolean combo = score(server, "#combo", 1) == 2;
        for (ServerLevel level : server.getAllLevels()) {
            if (pvp) {
                for (ServerPlayer p : level.players()) {
                    if (!p.isAlive()) {
                        // the player was killed: wait until PvP Start is pressed again
                        stopFight(server);
                        pvp = false;
                    }
                }
            }
            List<LivingEntity> found = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                // the bot's name tag is its heart counter
                if (e instanceof LivingEntity living && !(e instanceof ServerPlayer)
                        && e.getCustomName() != null
                        && e.getCustomName().getString().contains("\u2764")) {
                    found.add(living);
                }
            }
            for (LivingEntity self : found) {
                if (self.isAlive()) {
                    self.setArrowCount(0);
                    for (ServerPlayer p : level.players()) p.setArrowCount(0);
                    think(level, self, d, kit, pvp, combo);
                    showHearts(self);
                } else {
                    Bot dead = bots.remove(self.getUUID());
                    if (dead != null) cleanUp(level, dead);
                }
            }
        }
    }

    private void stopFight(MinecraftServer server) {
        Objective objective = server.getScoreboard().getObjective("pb");
        if (objective != null) {
            server.getScoreboard()
                    .getOrCreatePlayerScore(ScoreHolder.forNameOnly("#pvp"), objective).set(1);
        }
    }

    private int score(MinecraftServer server, String name, int fallback) {
        Objective objective = server.getScoreboard().getObjective("pb");
        if (objective == null) return fallback;
        int value = server.getScoreboard()
                .getOrCreatePlayerScore(ScoreHolder.forNameOnly(name), objective).get();
        return value == 0 ? fallback : value;
    }

    private void showHearts(LivingEntity self) {
        double hearts = Math.ceil(self.getHealth()) / 2.0;
        String number = hearts == Math.floor(hearts) ? String.valueOf((int) hearts) : String.valueOf(hearts);
        self.setCustomName(Component.literal("\u2764 ").withColor(0xFF1111)
                .append(Component.literal(number).withColor(0xFFFFFF)));
    }

    private void think(ServerLevel level, LivingEntity self, int d, int kit, boolean pvp, boolean combo) {
        if (!bots.containsKey(self.getUUID())) placeOnGround(level, self);
        Bot bot = bots.computeIfAbsent(self.getUUID(), id -> new Bot());
        agePlanks(level, bot);
        self.setPose(Pose.STANDING);
        if (bot.d != d) {
            bot.d = d;
            bot.apples = new int[] {1, 2, 6, 0}[d];
        }

        ServerPlayer target = null;
        double best = 48;
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) continue;
            double distance = self.distanceTo(p);
            if (distance < best) {
                best = distance;
                target = p;
            }
        }

        if (bot.cooldown > 0) bot.cooldown--;
        if (bot.crystalCooldown > 0) bot.crystalCooldown--;
        double dx = target == null ? 0 : target.getX() - self.getX();
        double dz = target == null ? 1 : target.getZ() - self.getZ();
        double flat = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
        double fx = dx / flat;
        double fz = dz / flat;

        boolean newHit = self.hurtTime > bot.lastHurt;
        bot.lastHurt = self.hurtTime;
        if (newHit) {
            bot.stun = new int[] {10, 7, 2, 12}[d];
            if (combo) {
                // Combo Mode: every hit launches the bot and it can be hit again at once
                try { var f = Entity.class.getDeclaredField("invulnerableTime"); f.setAccessible(true); f.setInt(self, 0); } catch (ReflectiveOperationException ignored) { }
                self.setDeltaMovement(-fx * 0.3, 0.45, -fz * 0.3);
                self.resetFallDistance();
                bot.stun = 16;
            }
        } else if (bot.stun > 0) {
            bot.stun--;
        }

        if (d == 3) {
            // Unbeatable: a practice dummy. No attacks, no damage, only knockback.
            cleanCrystal(level, bot);
            self.stopUsingItem();
            self.setHealth(self.getMaxHealth());
            bot.state = State.FIGHT;
            bot.smashing = false;
            if (target != null) {
                face(self, fx, fz);
                if (!climb(level, self, target, bot, flat, fx, fz)) {
                    double go = flat > 3.5 ? 0.12 : 0;
                    walk(self, bot, fx * go, fz * go);
                    if (self.onGround() && self.horizontalCollision) jump(self);
                }
            }
            return;
        }

        if (!pvp || target == null) {
            cleanUp(level, bot);
            self.stopUsingItem();
            self.setSprinting(false);
            bot.state = State.FIGHT;
            bot.smashing = false;
            bot.draw = 0;
            bot.apples = new int[] {1, 2, 6, 0}[d];
            hold(self, weapon(kit));
            if (target != null) face(self, fx, fz);
            return;
        }

        double speed = new double[] {0.14, 0.19, 0.29}[d];
        int lowHealth = d == 2 ? 10 : 7;
        if (bot.state == State.FIGHT && !bot.smashing && kit != 5 && bot.apples > 0
                && self.getHealth() <= lowHealth) {
            self.stopUsingItem();
            bot.draw = 0;
            if (d == 2 && self.onGround() && random.nextBoolean()) {
                bot.state = State.TOWER;
                bot.base = self.blockPosition();
                bot.height = 0;
                bot.timer = 60;
                self.teleportTo(bot.base.getX() + 0.5, self.getY(), bot.base.getZ() + 0.5);
                hold(self, Items.OAK_PLANKS);
            } else {
                bot.state = State.FLEE;
                bot.timer = new int[] {20, 25, 35}[d];
            }
        }

        switch (bot.state) {
            case FLEE -> {
                face(self, -fx, -fz);
                self.setSprinting(true);
                walk(self, bot, -fx * speed * 1.15, -fz * speed * 1.15);
                if (self.onGround() && self.horizontalCollision) jump(self);
                if (--bot.timer <= 0 || flat > 10) startEating(self, bot);
            }
            case TOWER -> {
                face(self, fx, fz);
                self.setXRot(89);
                walk(self, bot, 0, 0);
                if (self.onGround() && bot.height < 4) jump(self);
                if (bot.height < 4 && self.getY() >= bot.base.getY() + 1.0
                        && level.getBlockState(bot.base).canBeReplaced()) {
                    level.setBlockAndUpdate(bot.base, Blocks.OAK_PLANKS.defaultBlockState());
                    swing(self);
                    placeSound(level, bot.base);
                    bot.tower.add(bot.base);
                    bot.base = bot.base.above();
                    bot.height++;
                }
                if (bot.height >= 4 && self.onGround() || --bot.timer <= 0) startEating(self, bot);
            }
            case EAT -> {
                face(self, fx, fz);
                double back = bot.tower.isEmpty() ? speed * 0.3 : 0;
                walk(self, bot, -fx * back, -fz * back);
                if (--bot.timer <= 0) {
                    self.stopUsingItem();
                    bot.apples--;
                    self.setHealth(Math.min(self.getMaxHealth(), self.getHealth() + 8));
                    hold(self, weapon(kit));
                    cleanUp(level, bot);
                    bot.state = State.FIGHT;
                }
            }
            case FIGHT -> {
                face(self, fx, fz);
                self.setXRot((float) -Math.toDegrees(Math.atan2(target.getEyeY() - self.getEyeY(), flat)));
                if (!bot.smashing && climb(level, self, target, bot, flat, fx, fz)) return;
                if (bridge(level, self, target, bot, speed, fx, fz)) return;
                if (kit == 6) {
                    bow(level, self, target, bot, d, speed, flat, fx, fz);
                } else if (kit == 2) {
                    mace(level, self, target, bot, d, speed, flat, fx, fz);
                } else if (kit == 3 && crystal(level, self, target, bot, d, flat, fx, fz)) {
                    walk(self, bot, 0, 0);
                } else {
                    melee(level, self, target, bot, d, kit, speed, flat, fx, fz);
                }
            }
        }
    }

    private void melee(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                       int d, int kit, double speed, double flat, double fx, double fz) {
        hold(self, weapon(kit));
        if (--bot.strafeTimer <= 0) {
            bot.strafe = random.nextBoolean() ? 1 : -1;
            bot.strafeTimer = 10 + random.nextInt(18);
        }
        double forward;
        double side = 0;
        if (bot.retreat > 0) {
            bot.retreat--;
            forward = -0.5;
        } else if (flat > 3.0) {
            forward = 1.0;
        } else {
            forward = flat < 2.0 ? -0.3 : 0.35;
            side = new double[] {0, 0.3, 0.8}[d] * bot.strafe;
        }
        self.setSprinting(forward > 0.9);
        walk(self, bot, (fx * forward - fz * side) * speed, (fz * forward + fx * side) * speed);
        if (self.onGround() && (self.horizontalCollision || (d == 2 && bot.cooldown == 6 && flat < 3.5))) {
            jump(self);
        }

        double reach = new double[] {2.5, 2.7, 3.0}[d];
        if (bot.stun == 0 && bot.cooldown == 0 && self.distanceTo(target) <= reach
                && self.hasLineOfSight(target)) {
            swing(self);
            bot.cooldown = new int[] {26, 18, 11}[d];
            if (random.nextDouble() < new double[] {0.4, 0.25, 0.0}[d]) return; // miss
            float damage = kit == 5 ? 1.0f : new float[] {3f, 4f, 7f}[d];
            if (d == 2 && !self.onGround() && self.getDeltaMovement().y < 0) damage *= 1.5f;
            if (target.hurtServer(level, level.damageSources().mobAttack(self), damage) && d == 2) {
                target.push(fx * 0.3, 0.02, fz * 0.3); // sprint knockback for combos
                bot.retreat = 3;                       // w-tap
            }
        }
    }

    /** Wind charge launch, then a falling mace smash. */
    private void mace(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                      int d, double speed, double flat, double fx, double fz) {
        if (bot.smashing) {
            bot.airTicks++;
            bot.apex = Math.max(bot.apex, self.getY());
            self.resetFallDistance();
            double air = Math.min(new double[] {0.2, 0.28, 0.4}[d], flat / 4);
            walk(self, bot, fx * air, fz * air);
            boolean falling = self.getDeltaMovement().y < 0;
            if (falling) hold(self, Items.MACE);
            if (falling && self.distanceTo(target) <= 3.4) {
                swing(self);
                float damage = new float[] {5f, 7f, 11f}[d]
                        + (float) Math.min(d * 3, Math.max(0, bot.apex - self.getY()));
                target.hurtServer(level, level.damageSources().mobAttack(self), damage);
                Vec3 v = self.getDeltaMovement();
                self.setDeltaMovement(v.x, 0.5, v.z);
                bot.smashing = false;
                bot.cooldown = new int[] {60, 45, 22}[d];
            } else if (bot.airTicks > 5 && self.onGround()) {
                bot.smashing = false;
                bot.cooldown = new int[] {50, 35, 15}[d];
            }
            return;
        }
        if (bot.cooldown == 0 && bot.stun == 0 && self.onGround() && flat < 9) {
            hold(self, Items.WIND_CHARGE);
            swing(self);
            double push = Math.min(0.45, flat / 18);
            self.setDeltaMovement(fx * push, new double[] {0.85, 1.0, 1.15}[d], fz * push);
            bot.smashing = true;
            bot.airTicks = 0;
            bot.apex = self.getY();
            return;
        }
        hold(self, Items.MACE);
        double forward = flat > 4 ? 1.0 : 0.0;
        self.setSprinting(forward > 0.9);
        walk(self, bot, fx * forward * speed, fz * forward * speed);
        if (self.onGround() && self.horizontalCollision) jump(self);
    }

    /** Keep distance, draw the bow, shoot a real arrow. */
    private void bow(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                     int d, double speed, double flat, double fx, double fz) {
        hold(self, Items.BOW);
        if (--bot.strafeTimer <= 0) {
            bot.strafe = random.nextBoolean() ? 1 : -1;
            bot.strafeTimer = 15 + random.nextInt(20);
        }
        double forward = flat > 16 ? 1.0 : flat < 7 ? -0.9 : 0;
        double side = new double[] {0.1, 0.3, 0.6}[d] * bot.strafe;
        walk(self, bot, (fx * forward - fz * side) * speed, (fz * forward + fx * side) * speed);
        if (self.onGround() && self.horizontalCollision) jump(self);

        if (bot.draw == 0) {
            if (bot.cooldown == 0 && self.hasLineOfSight(target)) {
                self.startUsingItem(InteractionHand.MAIN_HAND);
                bot.draw = new int[] {30, 24, 18}[d];
            }
            return;
        }
        if (--bot.draw > 0) return;
        self.stopUsingItem();
        double x = self.getX() + fx * 0.7;
        double y = self.getEyeY() - 0.1;
        double z = self.getZ() + fz * 0.7;
        double v = 2.0;
        double tx = target.getX() - x;
        double ty = target.getY() + 1.0 - y;
        double tz = target.getZ() - z;
        double distance = Math.max(0.5, Math.sqrt(tx * tx + tz * tz));
        double ticks = distance / v;
        double spread = new double[] {0.18, 0.09, 0.02}[d];
        double mx = tx / distance * v + random.nextGaussian() * spread;
        double my = ty / ticks + 0.027 * ticks + random.nextGaussian() * spread;
        double mz = tz / distance * v + random.nextGaussian() * spread;
        run(level, String.format(Locale.ROOT,
                "summon minecraft:arrow %.3f %.3f %.3f {Motion:[%.4fd,%.4fd,%.4fd],damage:%.1fd,pickup:0b}",
                x, y, z, mx, my, mz, new double[] {1.5, 2.0, 3.0}[d]));
        bot.cooldown = new int[] {30, 18, 5}[d];
    }

    /** Obsidian, then end crystal, then hit the crystal. Returns false when it cannot. */
    private boolean crystal(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                            int d, double flat, double fx, double fz) {
        if (bot.crystalStep == 0) {
            if (bot.crystalCooldown > 0 || bot.stun > 0 || flat > 4.5) return false;
            BlockPos pos = BlockPos.containing(target.getX() - fx * 1.3, target.getY(), target.getZ() - fz * 1.3);
            if (pos.equals(target.blockPosition()) || pos.equals(self.blockPosition())
                    || !level.getBlockState(pos).canBeReplaced()
                    || !level.getBlockState(pos.above()).canBeReplaced()
                    || level.getBlockState(pos.below()).canBeReplaced()) {
                return false;
            }
            hold(self, Items.OBSIDIAN);
            swing(self);
            aim(self, pos);
            level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
            bot.obsidian = pos;
            bot.crystalStep = 1;
            bot.crystalTimer = new int[] {14, 9, 4}[d];
            return true;
        }
        if (--bot.crystalTimer > 0) return true;
        if (bot.crystalStep == 1) {
            hold(self, Items.END_CRYSTAL);
            swing(self);
            BlockPos p = bot.obsidian;
            run(level, String.format(Locale.ROOT,
                    "summon minecraft:end_crystal %.1f %d %.1f {Tags:[\"pbc\"],ShowBottom:0b}",
                    p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5));
            bot.crystalStep = 2;
            bot.crystalTimer = new int[] {18, 10, 4}[d];
        } else {
            swing(self);
            run(level, "effect give @e[type=minecraft:mannequin,tag=pbbot] minecraft:resistance 1 3 true");
            run(level, "damage @e[type=minecraft:end_crystal,tag=pbc,limit=1] 1 minecraft:generic");
            cleanCrystal(level, bot);
            bot.crystalCooldown = new int[] {90, 55, 20}[d];
        }
        return true;
    }

    private void run(ServerLevel level, String command) {
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withLevel(level).withSuppressedOutput(), command);
    }

    private Item weapon(int kit) {
        return switch (kit) {
            case 2 -> Items.MACE;
            case 5 -> Items.AIR;
            case 6 -> Items.BOW;
            default -> Items.DIAMOND_SWORD;
        };
    }

    private void hold(LivingEntity self, Item item) {
        if (self.getMainHandItem().getItem() != item) {
            self.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(item));
        }
    }

    private void swing(LivingEntity self) {
        self.swing(InteractionHand.MAIN_HAND, self.getMainHandItem().getAttackAnimation(), true);
    }

    private void startEating(LivingEntity self, Bot bot) {
        bot.state = State.EAT;
        bot.timer = 34;
        self.setSprinting(false);
        hold(self, Items.GOLDEN_APPLE);
        self.startUsingItem(InteractionHand.MAIN_HAND);
    }

    private void cleanCrystal(ServerLevel level, Bot bot) {
        if (bot.obsidian != null) {
            run(level, "kill @e[type=minecraft:end_crystal,tag=pbc]");
            if (level.getBlockState(bot.obsidian).is(Blocks.OBSIDIAN)) {
                level.setBlockAndUpdate(bot.obsidian, Blocks.AIR.defaultBlockState());
            }
            bot.obsidian = null;
        }
        bot.crystalStep = 0;
    }

    private void cleanUp(ServerLevel level, Bot bot) {
        for (BlockPos pos : bot.tower) {
            if (level.getBlockState(pos).is(Blocks.OAK_PLANKS)) {
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
        bot.tower.clear();
        for (BlockPos pos : bot.planks.keySet()) removePlank(level, pos);
        bot.planks.clear();
        bot.climbing = false;
        bot.stuck = 0;
        bot.bridgeWait = 0;
        bot.noMove = 0;
        bot.hopeless = 0;
        cleanCrystal(level, bot);
    }

    /** Never start half inside the ground: find a free spot with a floor. */
    private void placeOnGround(ServerLevel level, LivingEntity self) {
        BlockPos start = self.blockPosition();
        for (int i = 0; i <= 24; i++) {
            int dy = i % 2 == 1 ? (i + 1) / 2 : -i / 2;
            BlockPos p = start.above(dy);
            if (level.getBlockState(p).canBeReplaced() && level.getBlockState(p.above()).canBeReplaced()
                    && !level.getBlockState(p.below()).canBeReplaced()) {
                self.teleportTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
                return;
            }
        }
    }

    /** Gets out of holes and pillars up to a player who is higher. */
    private boolean climb(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                          double flat, double fx, double fz) {
        if (!bot.climbing) {
            // has the bot moved in the last 30 ticks?
            if (++bot.noMove >= 30) {
                double moved = Math.hypot(self.getX() - bot.markX, self.getZ() - bot.markZ);
                boolean trapped = moved < 1.2 && flat > 3.5;
                bot.hopeless = trapped ? bot.hopeless + 1 : 0;
                if (trapped) bot.stuck = 100;
                bot.noMove = 0;
                bot.markX = self.getX();
                bot.markZ = self.getZ();
            }
            // still trapped after several tries: jump out next to the player
            if (bot.hopeless >= 5 && target.onGround()) {
                self.teleportTo(target.getX() - fx * 2, target.getY(), target.getZ() - fz * 2);
                placeOnGround(level, self);
                bot.hopeless = 0;
                return true;
            }
            // count only on the ground, and do not reset while jumping
            if (self.onGround()) {
                boolean below = target.getY() - self.getY() > 1.4 && flat < 14;
                if (below) bot.stuck++;
                else if (bot.stuck < 100) bot.stuck = 0;
            }
            if (bot.stuck < 12 || !self.onGround()) return false;
            bot.climbing = true;
            bot.stuck = 0;
            bot.climbHeight = 0;
            bot.climbBase = self.blockPosition();
            self.teleportTo(bot.climbBase.getX() + 0.5, self.getY(), bot.climbBase.getZ() + 0.5);
        }
        hold(self, Items.OAK_PLANKS);
        walk(self, bot, 0, 0);
        face(self, fx, fz);
        self.setXRot(89); // look at the block under the feet
        BlockPos ahead = BlockPos.containing(self.getX() + fx, self.getY() + 0.1, self.getZ() + fz);
        boolean wayOut = level.getBlockState(ahead).canBeReplaced()
                && level.getBlockState(ahead.above()).canBeReplaced();
        boolean done = (bot.climbHeight >= 1 && wayOut && self.getY() >= target.getY() - 0.3)
                || bot.climbHeight >= 30
                || !level.getBlockState(bot.climbBase.above(2)).canBeReplaced();
        if (done) {
            if (self.onGround()) bot.climbing = false;
            return bot.climbing;
        }
        if (self.onGround()) jump(self);
        if (self.getY() >= bot.climbBase.getY() + 1.0 && level.getBlockState(bot.climbBase).canBeReplaced()) {
            placePlank(level, bot, bot.climbBase);
            swing(self);
            bot.climbBase = bot.climbBase.above();
            bot.climbHeight++;
        }
        return true;
    }

    /** Bridges like a player: turns around, crouches, looks down, places, steps back. */
    private boolean bridge(ServerLevel level, LivingEntity self, ServerPlayer target, Bot bot,
                           double speed, double fx, double fz) {
        if (!self.onGround() || bot.smashing || target.getY() < self.getY() - 1) return false;
        BlockPos ahead = BlockPos.containing(self.getX() + fx * 0.7, self.getY() - 0.5, self.getZ() + fz * 0.7);
        boolean gap = level.getBlockState(ahead).canBeReplaced()
                && level.getBlockState(ahead.below()).canBeReplaced();
        if (!gap && bot.bridgeWait == 0) return false;
        hold(self, Items.OAK_PLANKS);
        self.setSprinting(false);
        self.setPose(Pose.CROUCHING);
        face(self, -fx, -fz); // back to the player
        self.setXRot(78);
        if (gap) {
            walk(self, bot, 0, 0); // wait and aim before placing
            if (++bot.bridgeWait >= 5) {
                placePlank(level, bot, ahead);
                swing(self);
                bot.bridgeWait = 1;
            }
        } else {
            walk(self, bot, fx * speed * 0.35, fz * speed * 0.35);
            if (++bot.bridgeWait > 8) bot.bridgeWait = 0;
        }
        return true;
    }

    private void aim(LivingEntity self, BlockPos pos) {
        double x = pos.getX() + 0.5 - self.getX();
        double y = pos.getY() + 0.5 - self.getEyeY();
        double z = pos.getZ() + 0.5 - self.getZ();
        face(self, x, z);
        self.setXRot((float) -Math.toDegrees(Math.atan2(y, Math.sqrt(x * x + z * z))));
    }

    private void placeSound(ServerLevel level, BlockPos pos) {
        run(level, String.format(Locale.ROOT, "playsound minecraft:block.wood.place block @a %d %d %d",
                pos.getX(), pos.getY(), pos.getZ()));
    }

    private void placePlank(ServerLevel level, Bot bot, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.OAK_PLANKS.defaultBlockState());
        placeSound(level, pos);
        bot.planks.put(pos, 400);
    }

    private void removePlank(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(Blocks.OAK_PLANKS)) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private void agePlanks(ServerLevel level, Bot bot) {
        bot.planks.entrySet().removeIf(entry -> {
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() > 0) return false;
            removePlank(level, entry.getKey());
            return true;
        });
    }

    private void face(LivingEntity self, double x, double z) {
        float yaw = (float) Math.toDegrees(Math.atan2(-x, z));
        self.setYRot(yaw);
        self.setYHeadRot(yaw);
        self.setYBodyRot(yaw);
    }

    private void walk(LivingEntity self, Bot bot, double x, double z) {
        if (bot.stun > 0) return; // let knockback happen
        Vec3 v = self.getDeltaMovement();
        self.setDeltaMovement(x, v.y, z);
    }

    private void jump(LivingEntity self) {
        Vec3 v = self.getDeltaMovement();
        self.setDeltaMovement(v.x, 0.42, v.z);
    }
}
