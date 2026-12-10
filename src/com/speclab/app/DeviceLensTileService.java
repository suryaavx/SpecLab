package com.speclab.app;

import android.content.Intent;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public class DeviceLensTileService extends TileService {
    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        Intent svc = new Intent(this, OverlayService.class);
        svc.setAction(OverlayService.notifActive ? OverlayService.ACTION_STOP_NOTIF : OverlayService.ACTION_START_NOTIF);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
        else startService(svc);
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;
        tile.setState(OverlayService.notifActive ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel("SpecLab Monitor");
        tile.updateTile();
    }
}
