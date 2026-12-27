package io.github.jmcjm.bte.shared.portals;

public interface IPortalPlayerData {
    void setPortalState(boolean inPortal, String color);
    int getPortalTime();
    void setPortalTime(int time);
}
