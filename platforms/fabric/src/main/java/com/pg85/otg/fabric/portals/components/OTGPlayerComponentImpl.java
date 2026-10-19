package com.pg85.otg.fabric.portals.components;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public class OTGPlayerComponentImpl implements OTGPlayerComponent {

    private final Player player;
    private boolean inPortal = false;
    private String portalColor = "default";
    private int portalTime = 0;

    // Return position for portal linking
    private String returnDimension = "";
    private int returnX = 0;
    private int returnY = 0;
    private int returnZ = 0;

    public OTGPlayerComponentImpl(Player player) {
        this.player = player;
    }

    @Override
    public boolean isInPortal() {
        return inPortal;
    }

    @Override
    public void setInPortal(boolean inPortal) {
        this.inPortal = inPortal;
        if (!inPortal) {
            this.portalTime = 0;
        }
    }

    @Override
    public String getPortalColor() {
        return portalColor;
    }

    @Override
    public void setPortalColor(String color) {
        this.portalColor = color;
    }

    @Override
    public int getPortalTime() {
        return portalTime;
    }

    @Override
    public void setPortalTime(int time) {
        this.portalTime = time;
    }

    @Override
    public void incrementPortalTime() {
        this.portalTime++;
    }

    @Override
    public void setPortalState(boolean inPortal, String color) {
        this.inPortal = inPortal;
        this.portalColor = color;
        if (!inPortal) {
            this.portalTime = 0;
        }
    }

    @Override
    public void serverTick() {
        if (inPortal) {
            portalTime++;
        } else {
            portalTime = 0;
        }
        // Reset inPortal flag - will be set again if still in portal
        inPortal = false;
    }

    @Override
    public void readData(ValueInput input) {
        this.inPortal = input.getBooleanOr("inPortal", false);
        this.portalColor = input.getStringOr("portalColor", "");
        this.portalTime = input.getIntOr("portalTime", 0);
        if (this.portalColor.isEmpty()) {
            this.portalColor = "default";
        }
    }

    @Override
    public void writeData(ValueOutput output) {
        output.putBoolean("inPortal", inPortal);
        output.putString("portalColor", portalColor);
        output.putInt("portalTime", portalTime);
    }
}
