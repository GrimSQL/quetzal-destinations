package com.quetzaldestinations;

import java.awt.Rectangle;
import java.util.Arrays;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Point;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.widgets.Widget;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
    name = "Quetzal Destinations",
    description = "List and select Varlamore destinations beside the Quetzal map",
    tags = {"quetzal", "varlamore", "travel", "whistle"}
)
public final class QuetzalDestinationsPlugin extends Plugin
{
    @Inject private Client client;
    @Inject private OverlayManager overlayManager;
    @Inject private QuetzalDestinationsOverlay overlay;

    private Widget activeIcons;
    private int page;

    @Override
    protected void startUp()
    {
        overlayManager.add(overlay);
    }

    @Override
    protected void shutDown()
    {
        overlayManager.remove(overlay);
        activeIcons = null;
        page = 0;
    }

    QuetzalDestinationsOverlay.Panel readPanel()
    {
        QuetzalMap map = QuetzalMap.read(client);
        Widget icons = map == null ? null : map.icons;
        if (icons != activeIcons)
        {
            activeIcons = icons;
            page = 0;
        }
        if (map == null)
        {
            return null;
        }

        Rectangle inventory = QuetzalMap.inventoryBounds(client);
        return inventory == null ? null : new QuetzalDestinationsOverlay.Panel(map, inventory, page);
    }

    @Subscribe
    public void onPostMenuSort(PostMenuSort event)
    {
        QuetzalDestinationsOverlay.Panel panel = readPanel();
        if (panel == null || client.isMenuOpen())
        {
            return;
        }

        Point mouse = client.getMouseCanvasPosition();
        int x = mouse.getX();
        int y = mouse.getY();
        if (!panel.bounds.contains(x, y))
        {
            return;
        }

        Menu menu = client.getMenu();
        MenuEntry[] cancel = Arrays.stream(menu.getMenuEntries())
            .filter(entry -> entry.getType() == MenuAction.CANCEL)
            .limit(1)
            .toArray(MenuEntry[]::new);
        menu.setMenuEntries(cancel);

        QuetzalMap.Destination destination = panel.destinationAt(x, y);
        if (destination != null && destination.canSelect)
        {
            // Let the game handle the original map widget operation when the player clicks.
            menu.createMenuEntry(-1)
                .setOption(destination.action)
                .setType(MenuAction.CC_OP)
                .setIdentifier(1)
                .setParam0(destination.icon.getIndex())
                .setParam1(destination.icon.getId())
                .setItemId(destination.icon.getItemId())
                .setWorldViewId(-1)
                .setForceLeftClick(true);
        }
        else if (panel.page > 0 && panel.previous.contains(x, y))
        {
            addPageEntry(menu, "Previous page", panel.page - 1);
        }
        else if (panel.page + 1 < panel.pageCount && panel.next.contains(x, y))
        {
            addPageEntry(menu, "Next page", panel.page + 1);
        }
    }

    private void addPageEntry(Menu menu, String option, int destinationPage)
    {
        menu.createMenuEntry(-1)
            .setOption(option)
            .setType(MenuAction.RUNELITE)
            .setForceLeftClick(true)
            .onClick(entry -> page = destinationPage);
    }
}
