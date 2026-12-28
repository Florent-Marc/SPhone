package com.dev.sphone.mod.common.packets.server.call;

import com.dev.sphone.SPhone;
import com.dev.sphone.mod.common.items.ItemPhone;
import com.dev.sphone.mod.common.packets.client.PacketOpenPhone;
import com.dev.sphone.mod.common.packets.client.PacketStopSound;
import com.dev.sphone.mod.server.bdd.MethodesBDDImpl;
import com.dev.sphone.mod.utils.UtilsServer;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Objects;

public class PacketCallResponse implements IMessage {

    private String targetName;

    public PacketCallResponse() {
    }

    public PacketCallResponse(String targetName) {
        this.targetName = targetName;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.targetName = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, this.targetName);
    }

    public static class ServerHandler implements IMessageHandler<PacketCallResponse, IMessage> {
        @Override
        @SideOnly(Side.SERVER)
        public IMessage onMessage(PacketCallResponse message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            EntityPlayerMP receiver = Objects.requireNonNull(player.getServer()).getPlayerList()
                    .getPlayerByUsername(message.targetName);

            if (receiver != null) {
                String callerNumber = MethodesBDDImpl.getDatabaseInstance().getNumero(UtilsServer.getSimCard(player));
                for (int slot = 0; slot < receiver.inventory.getSizeInventory(); slot++) {
                    ItemStack phone = receiver.inventory.getStackInSlot(slot);
                    if (phone.getItem() instanceof ItemPhone && callerNumber != null
                            && callerNumber.equals(ItemPhone.getCallSender(phone))) {
                        ItemPhone.setCall(phone, null, null, false);
                    }
                }
                SPhone.network.sendTo(new PacketStopSound("sphone:ringtone"), receiver);
                SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.CLOSED_SENDER, player.getName()), receiver);
            }

            return null;
        }
    }
}
