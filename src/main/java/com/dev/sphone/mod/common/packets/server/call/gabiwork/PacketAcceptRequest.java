package com.dev.sphone.mod.common.packets.server.call.gabiwork;

import com.dev.sphone.mod.common.packets.server.call.PhoneCalls;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

public class PacketAcceptRequest implements IMessage {

    public String callId = "";
    public String contactName = "";

    public PacketAcceptRequest() {
        this.callId = "";
        this.contactName = "";

    }

    public PacketAcceptRequest(String callId, String contactName) {
        this.callId = callId;
        this.contactName = contactName;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.callId = ByteBufUtils.readUTF8String(buf);
        this.contactName = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, this.callId);
        ByteBufUtils.writeUTF8String(buf, this.contactName);
    }

    public static class ServerHandler implements IMessageHandler<PacketAcceptRequest, IMessage> {
        @Override
        @SideOnly(Side.SERVER)
        public IMessage onMessage(PacketAcceptRequest message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> PhoneCalls.accept(player, message.callId, message.contactName));
            return null;
        }
    }
}