package com.preform.bot;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Right-click the Remote to open our own menu. */
public class RemoteClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (level.isClientSide() && stack.getItem() == Items.CARROT_ON_A_STICK
                    && stack.getHoverName().getString().equals("Remote")) {
                Minecraft.getInstance().gui.setScreen(new RemoteScreen(0));
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
}
