package com.quetzaldestinations;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

final class QuetzalMap
{
    private static final int INVENTORY_WIDTH = 190;
    private static final int INVENTORY_HEIGHT = 261;

    final Widget icons;
    final List<Destination> destinations;

    QuetzalMap(Widget icons, List<Destination> destinations)
    {
        this.icons = icons;
        this.destinations = destinations;
    }

    static QuetzalMap read(Client client)
    {
        Widget icons = client.getWidget(InterfaceID.QuetzalMenu.ICONS);
        if (icons == null || icons.isHidden())
        {
            icons = client.getWidget(InterfaceID.QuetzalwhistleMenu.ICONS);
        }
        if (icons == null || icons.isHidden())
        {
            return null;
        }

        List<Destination> destinations = new ArrayList<>();
        for (Widget icon : icons.getDynamicChildren())
        {
            String[] actions = icon.getActions();
            if (icon.isHidden() || actions == null || actions.length == 0 || actions[0] == null)
            {
                continue;
            }

            String name = Text.removeTags(actions[0]).trim();
            if (!name.isEmpty())
            {
                destinations.add(new Destination(icon, actions[0], name));
            }
        }
        destinations.sort(Comparator.comparing(destination -> destination.name, String.CASE_INSENSITIVE_ORDER));
        return destinations.isEmpty() ? null : new QuetzalMap(icons, destinations);
    }

    static Rectangle inventoryBounds(Client client)
    {
        int component;
        int right;
        int bottom;
        switch (client.getTopLevelInterfaceId())
        {
            case InterfaceID.TOPLEVEL:
                component = InterfaceID.Toplevel.SIDE;
                right = 0;
                bottom = 0;
                break;
            case InterfaceID.TOPLEVEL_OSRS_STRETCH:
                component = InterfaceID.ToplevelOsrsStretch.SIDEMODAL;
                right = 26;
                bottom = 37;
                break;
            case InterfaceID.TOPLEVEL_PRE_EOC:
                component = InterfaceID.ToplevelPreEoc.SIDEMODAL;
                right = 7;
                bottom = 43;
                break;
            default:
                return null;
        }

        Widget side = client.getWidget(component);
        if (side != null && !side.isHidden())
        {
            Rectangle bounds = side.getBounds();
            if (bounds.width >= INVENTORY_WIDTH && bounds.height >= INVENTORY_HEIGHT && bounds.x > 0)
            {
                return bounds;
            }
        }

        if (right == 0)
        {
            return null;
        }

        // The resizable tab panel can be collapsed while the central map is open.
        Dimension canvas = client.getRealDimensions();
        return new Rectangle(canvas.width - right - INVENTORY_WIDTH, canvas.height - bottom - INVENTORY_HEIGHT,
            INVENTORY_WIDTH, INVENTORY_HEIGHT);
    }

    static final class Destination
    {
        // The map's on-op arguments carry the same locked and current flags as its hover script.
        private static final int DESTINATION_OP_SCRIPT = 5013;
        private static final int UNLOCKED_ARG = 5;
        private static final int CURRENT_ARG = 11;

        final Widget icon;
        final String action;
        final String name;
        final String status;
        final boolean canSelect;

        Destination(Widget icon, String action, String name)
        {
            this.icon = icon;
            this.action = action;
            this.name = name;
            Object[] listener = icon.getOnOpListener();
            String state = "";
            if (listener != null && listener.length == 12 && Integer.valueOf(DESTINATION_OP_SCRIPT).equals(listener[0]))
            {
                if (Integer.valueOf(1).equals(listener[CURRENT_ARG]))
                {
                    state = "Here";
                }
                else if (Integer.valueOf(0).equals(listener[UNLOCKED_ARG]))
                {
                    state = "Locked";
                }
            }
            status = state;
            canSelect = listener != null && status.isEmpty();
        }
    }
}
