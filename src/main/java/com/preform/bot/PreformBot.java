package com.preform.bot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.commands.Commands;
import net.minecraft.world.InteractionResult;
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
    private enum State { FIGHT, FLEE, EAT }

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
        boolean chasing;
        int highTicks;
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
    /** Oak planks that will vanish, with the ticks they have left. */
    private final Map<ServerLevel, Map<BlockPos, Integer>> planks = new HashMap<>();
    private boolean fighting;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(this::tick);

        // /remote gives the Remote again
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                dispatcher.register(Commands.literal("remote").executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    run(player.level(), "execute as " + player.getScoreboardName()
                            + " run function preformbot:give");
                    return 1;
                })));

        // planks placed by players during a fight also vanish
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (fighting && level instanceof ServerLevel server
                    && player.getItemInHand(hand).getItem() == Items.OAK_PLANKS) {
                BlockPos pos = hit.getBlockPos();
                if (!server.getBlockState(pos).canBeReplaced()) pos = pos.relative(hit.getDirection());
                if (server.getBlockState(pos).canBeReplaced()) remember(server, pos);
            }
            return InteractionResult.PASS;
        });
    }

    private void tick(MinecraftServer server) {
        int d = Math.max(0, Math.min(3, score(server, "#diff", 2) - 1));
        int kit = score(server, "#kit", 1);
        boolean pvp = score(server, "#pvp", 1) == 2;
        boolean combo = score(server, "#combo", 1) == 2;
        fighting = pvp;
        for (ServerLevel level : server.getAllLevels()) {
            agePlanks(level);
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
                double go = flat > 3.5 ? 0.12 : 0;
                walk(self, bot, fx * go, fz * go);
                if (self.onGround() && self.horizontalCollision) jump(self);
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
            bot.chasing = false;
            bot.highTicks = 0;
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
            bot.chasing = false;
            bot.state = State.FLEE;
            bot.timer = new int[] {20, 25, 35}[d];
        }

        switch (bot.state) {
            case FLEE -> {
                face(self, -fx, -fz);
                self.setSprinting(true);
                walk(self, bot, -fx * speed * 1.15, -fz * speed * 1.15);
                if (self.onGround() && self.horizontalCollision) jump(self);
                if (--bot.timer <= 0 || flat > 10) startEating(self, bot);
            }
            case EAT -> {
                face(self, fx, fz);
                double back = speed * 0.3;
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
                if (!bot.smashing && chaseUp(level, self, target, bot, d, speed, flat, fx, fz)) return;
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
            double air = Math.min(new double[] {0.28, 0.4, 0.55}[d], flat / 3);
            walk(self, bot, fx * air, fz * air);
            boolean falling = self.getDeltaMovement().y < 0;
            if (falling) hold(self, Items.MACE);
            if (falling && self.distanceTo(target) <= 3.4) {
                swing(self);
                double fall = Math.max(0, bot.apex - self.getY());
                // same curve as the mace: +4 per block for 3, then +2 for 5, then +1
                double bonus = fall <= 3 ? 4 * fall : fall <= 8 ? 12 + 2 * (fall - 3) : 22 + (fall - 8);
                float damage = (float) (6 * 1.5 + bonus * new double[] {0.35, 0.6, 1.0}[d]);
                run(level, String.format(Locale.ROOT, "particle minecraft:crit %.2f %.2f %.2f 0.4 0.6 0.4 0.6 50",
                        target.getX(), target.getY() + 1, target.getZ()));
                run(level, String.format(Locale.ROOT, "playsound minecraft:item.mace.smash_ground_heavy player @a %.2f %.2f %.2f",
                        target.getX(), target.getY(), target.getZ()));
                run(level, String.format(Locale.ROOT, "playsound minecraft:entity.player.attack.crit player @a %.2f %.2f %.2f",
                        target.getX(), target.getY(), target.getZ()));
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
        cleanCrystal(level, bot);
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
