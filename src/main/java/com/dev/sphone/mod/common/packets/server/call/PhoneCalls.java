package com.dev.sphone.mod.common.packets.server.call;

import com.dev.sphone.SPhone;
import com.dev.sphone.api.events.CallEvent;
import com.dev.sphone.api.voicemanager.VoiceManager;
import com.dev.sphone.api.voicemanager.voicechat.VoiceAddon;
import com.dev.sphone.mod.common.items.ItemPhone;
import com.dev.sphone.mod.common.packets.client.PacketOpenPhone;
import com.dev.sphone.mod.common.packets.client.PacketStopSound;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = SPhone.MOD_ID)
public final class PhoneCalls {

    private static final long RING_TIMEOUT_NANOS = 30_000_000_000L;
    private static final Map<UUID, PhoneCalls> BY_PLAYER = new HashMap<>();

    private final String id = UUID.randomUUID().toString();
    private final EntityPlayerMP caller;
    private final EntityPlayerMP receiver;
    private final ItemStack phone;
    private final String callerNumber;
    private final String receiverName;
    private final long started = System.nanoTime();
    private boolean connected;

    private PhoneCalls(EntityPlayerMP caller, EntityPlayerMP receiver, ItemStack phone,
                       String callerNumber, String receiverName) {
        this.caller = caller;
        this.receiver = receiver;
        this.phone = phone;
        this.callerNumber = callerNumber;
        this.receiverName = receiverName;
    }

    public static String dial(EntityPlayerMP caller, EntityPlayerMP receiver, ItemStack phone,
                              String callerNumber, String receiverName) {
        if (BY_PLAYER.containsKey(caller.getUniqueID()) || BY_PLAYER.containsKey(receiver.getUniqueID())) {
            failure(caller, receiverName, "busy");
            return null;
        }
        PhoneCalls call = new PhoneCalls(caller, receiver, phone, callerNumber, receiverName);
        BY_PLAYER.put(caller.getUniqueID(), call);
        BY_PLAYER.put(receiver.getUniqueID(), call);
        return call.id;
    }

    public static String incomingId(EntityPlayerMP receiver, ItemStack phone) {
        PhoneCalls call = BY_PLAYER.get(receiver.getUniqueID());
        return call != null && call.receiver == receiver && call.phone == phone && !call.connected
                ? call.id : "";
    }

    public static void accept(EntityPlayerMP receiver, String id, String callerName) {
        PhoneCalls call = BY_PLAYER.get(receiver.getUniqueID());
        if (call == null || call.receiver != receiver || call.connected || !call.id.equals(id)) {
            return;
        }

        if (!VoiceAddon.canJoinCall(call.caller) || !VoiceAddon.canJoinCall(receiver)
                || MinecraftForge.EVENT_BUS.post(new CallEvent.CreateCall(receiver, call.callerNumber))) {
            call.endRinging("voice_unavailable");
            failure(receiver, callerName, "voice_unavailable");
            return;
        }

        call.clearRinging();
        MinecraftForge.EVENT_BUS.post(new CallEvent.JoinCall(receiver, call.callerNumber));
        MinecraftForge.EVENT_BUS.post(new CallEvent.JoinCall(call.caller, call.callerNumber));
        VoiceManager.voiceManager.addPlayertoCall(receiver, call.callerNumber);
        VoiceManager.voiceManager.addPlayertoCall(call.caller, call.callerNumber);
        call.connected = true;
        SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.OPEN_CALL, call.receiverName, id), call.caller);
        SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.OPEN_CALL, callerName, id), receiver);
    }

    public static void cancel(EntityPlayerMP caller, String id) {
        PhoneCalls call = BY_PLAYER.get(caller.getUniqueID());
        if (call != null && call.caller == caller && !call.connected && call.id.equals(id)) {
            call.endRinging(null);
        }
    }

    public static void decline(EntityPlayerMP receiver, String id) {
        PhoneCalls call = BY_PLAYER.get(receiver.getUniqueID());
        if (call != null && call.receiver == receiver && !call.connected && call.id.equals(id)) {
            call.endRinging("declined");
        }
    }

    public static void hangUp(EntityPlayerMP player, String id) {
        PhoneCalls call = BY_PLAYER.get(player.getUniqueID());
        if (call != null && call.connected && call.id.equals(id)) {
            call.endConnected();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || BY_PLAYER.isEmpty()) {
            return;
        }
        long now = System.nanoTime();
        for (PhoneCalls call : new ArrayList<>(BY_PLAYER.values())) {
            if (!call.connected && now - call.started >= RING_TIMEOUT_NANOS
                    && BY_PLAYER.get(call.caller.getUniqueID()) == call) {
                call.endRinging("no_answer");
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        PhoneCalls call = BY_PLAYER.get(event.player.getUniqueID());
        if (call != null) {
            if (call.connected) {
                call.endConnected();
            } else {
                call.endRinging(event.player == call.receiver ? "no_answer" : null);
            }
        }
    }

    private void endConnected() {
        forget();
        VoiceAddon.removeFromActualGroup(caller);
        VoiceAddon.removeFromActualGroup(receiver);
        MinecraftForge.EVENT_BUS.post(new CallEvent.LeaveCall(caller, callerNumber));
        MinecraftForge.EVENT_BUS.post(new CallEvent.LeaveCall(receiver, callerNumber));
    }

    private void endRinging(String reason) {
        forget();
        clearRinging();
        SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.CLOSED_SENDER), receiver);
        if (reason != null) {
            failure(caller, receiverName, reason);
        }
    }

    private void clearRinging() {
        ItemPhone.setCall(phone, null, null, false);
        SPhone.network.sendTo(new PacketStopSound("sphone:ringtone"), receiver);
    }

    private void forget() {
        BY_PLAYER.remove(caller.getUniqueID());
        BY_PLAYER.remove(receiver.getUniqueID());
    }

    private static void failure(EntityPlayerMP player, String name, String reason) {
        SPhone.network.sendTo(new PacketOpenPhone(PacketOpenPhone.EnumAction.DONT_EXISTS,
                name, "sphone.phone." + reason), player);
    }
}
