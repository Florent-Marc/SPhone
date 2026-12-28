package com.dev.sphone.mod.common.packets.server.call.gabiwork;

import com.dev.sphone.SPhone;
import com.dev.sphone.mod.common.items.ItemPhone;
import com.dev.sphone.mod.common.packets.server.call.PhoneCalls;
import com.dev.sphone.mod.common.packets.client.PacketOpenPhone;
import com.dev.sphone.mod.common.phone.Contact;
import com.dev.sphone.mod.server.bdd.MethodesBDDImpl;
import com.dev.sphone.mod.utils.UtilsServer;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.SPacketCustomSound;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.Tuple;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.List;
import java.util.Objects;

public class PacketSendRequestCall implements IMessage {

    public String numberTarget = "";
    public String contactName = "";

    public PacketSendRequestCall() {
        this.numberTarget = "";
        this.contactName = "";
    }

    public PacketSendRequestCall(String numberTarget) {
        this.numberTarget = numberTarget;
        this.contactName = "";
    }

    public PacketSendRequestCall(String numberTarget, String contactName) {
        this.numberTarget = numberTarget;
        this.contactName = contactName;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.numberTarget = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        ByteBufUtils.writeUTF8String(buf, this.numberTarget);
    }

    public static class ServerHandler implements IMessageHandler<PacketSendRequestCall, IMessage> {
        @Override
        @SideOnly(Side.SERVER)
        public IMessage onMessage(PacketSendRequestCall message, MessageContext ctx) {
            EntityPlayerMP sender = ctx.getServerHandler().player;
            sender.getServerWorld().addScheduledTask(() -> dial(message, sender));
            return null;
        }

        private void dial(PacketSendRequestCall message, EntityPlayerMP sender) {

            boolean isUnknown = false;
            String senderNum = MethodesBDDImpl.getDatabaseInstance().getNumero(UtilsServer.getSimCard(sender));
            String targetNum = message.numberTarget;

            if (targetNum.startsWith("#31#")) {
                targetNum = targetNum.substring(4);
                isUnknown = true;
            }
            if (targetNum.isEmpty() || senderNum == null || senderNum.isEmpty()) {
                return;
            }
            if(targetNum.equals(senderNum)){
                return;
            }

            String simReceiver = MethodesBDDImpl.getDatabaseInstance().getSimFromNum(targetNum);

            if(simReceiver == null){
                sender.connection.sendPacket(new SPacketCustomSound("sphone:nonattrib", SoundCategory.MASTER, sender.getPosition().getX(), sender.getPosition().getY(), sender.getPosition().getZ(), 1f, 1f));
                SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.DONT_EXISTS, message.numberTarget), sender);
                return;
            }


            Tuple<EntityPlayerMP, ItemStack> receiverTuple = UtilsServer.getPlayerPhone(Objects.requireNonNull(sender.getServer()), targetNum);
            if(receiverTuple == null){
                sender.connection.sendPacket(new SPacketCustomSound("sphone:unjoinable", SoundCategory.MASTER, sender.getPosition().getX(), sender.getPosition().getY(), sender.getPosition().getZ(), 1f, 1f));
                SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.DONT_EXISTS, message.contactName.isEmpty() ? message.numberTarget : message.contactName), sender);
                return;
            }
            EntityPlayerMP receiver = receiverTuple.getFirst();
            ItemStack receiverPhone = receiverTuple.getSecond();

            Contact contact = new Contact(-1, "Unknown", "", targetNum, "");
            if(message.contactName.isEmpty()) {
                List<Contact> contacts = MethodesBDDImpl.getDatabaseInstance().getContacts(UtilsServer.getSimCard(sender));
                for (Contact cont : contacts) {
                    if (cont.getNumero().equals(targetNum) && !isUnknown) {
                        contact = cont;
                        break;
                    }
                }
            }

            String contactName = contact.getId() == -1 ? targetNum : (contact.getName() + " " + contact.getLastname()).trim();
            String callId = PhoneCalls.dial(sender, receiver, receiverPhone, senderNum, contactName);
            if (callId == null) {
                return;
            }

            ItemPhone.setCall(receiverPhone, senderNum, contactName, isUnknown);
            receiver.connection.sendPacket(new SPacketCustomSound("sphone:ringtone", SoundCategory.MASTER,
                    receiver.getPosition().getX(), receiver.getPosition().getY(), receiver.getPosition().getZ(), 1f, 1f));
            SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.WAIT_CALL, contactName, callId), sender);
        }
    }
}