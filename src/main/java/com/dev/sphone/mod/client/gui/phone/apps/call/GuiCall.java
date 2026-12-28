package com.dev.sphone.mod.client.gui.phone.apps.call;

import com.dev.sphone.SPhone;
import com.dev.sphone.mod.client.gui.phone.GuiBase;
import com.dev.sphone.mod.client.gui.phone.GuiHome;
import com.dev.sphone.mod.common.packets.server.call.gabiwork.PacketQuitCall;
import fr.aym.acsguis.component.panel.GuiPanel;
import fr.aym.acsguis.component.textarea.GuiLabel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

import java.util.ArrayList;
import java.util.List;

public class GuiCall extends GuiBase {

    private final String s;
    private final boolean connected;
    private final String callId;
    private final String statusKey;
    private long Timestart;
    private GuiLabel time;

    public GuiCall(GuiScreen parent, String s) {
        this(parent, s, true, "");
    }

    public GuiCall(GuiScreen parent, String s, boolean connected, String detail) {
        super(new GuiHome().getGuiScreen());
        this.s = s;
        this.connected = connected;
        this.callId = connected ? detail : "";
        this.statusKey = !connected && !detail.isEmpty() ? detail : "sphone.phone.ended";
        mc.getSoundHandler().stop("sphone:ringtone", SoundCategory.MASTER);
    }

    @Override
    public void GuiInit() {
        super.GuiInit();
        Timestart = System.currentTimeMillis();
        time = new GuiLabel(connected ? "00:00" : I18n.format(statusKey));
        time.setCssId("time");
        time.setCssCode("color: red;");
        getBackground().add(time);

        GuiLabel number = new GuiLabel(s);
        number.setCssId("number");
        getBackground().add(number);

        GuiPanel exit = new GuiPanel();
        exit.setCssClass("exit");
        exit.addClickListener((mouseX, mouseY, mouseButton) -> {
            if (mouseButton == 0) {
                mc.getSoundHandler().stop("sphone:nonattrib", SoundCategory.MASTER);
                mc.getSoundHandler().stop("sphone:ringtone", SoundCategory.MASTER);
                mc.getSoundHandler().stop("sphone:unjoinable", SoundCategory.MASTER);
                mc.displayGuiScreen(new GuiHome().getGuiScreen());
                if (connected) {
                    SPhone.network.sendToServer(new PacketQuitCall(callId));
                }
            }
        });
        getBackground().add(exit);
    }

    @Override
    public void guiClose() {
        super.guiClose();
        mc.getSoundHandler().stop("sphone:nonattrib", SoundCategory.MASTER);
        mc.getSoundHandler().stop("sphone:ringtone", SoundCategory.MASTER);
        mc.getSoundHandler().stop("sphone:unjoinable", SoundCategory.MASTER);
    }

    @Override
    public void tick() {
        super.tick();
        if (!connected) {
            return;
        }
        long time = System.currentTimeMillis() - Timestart;
        long seconds = time / 1000;
        long minutes = seconds / 60;
        seconds = seconds % 60;
        this.time.setText(String.format("%02d:%02d", minutes, seconds));
    }

    @Override
    public List<ResourceLocation> getCssStyles() {
        List<ResourceLocation> styles = new ArrayList<>();
        styles.add(new ResourceLocation("sphone:css/base.css"));
        styles.add(new ResourceLocation("sphone:css/call.css"));
        return styles;
    }
}
