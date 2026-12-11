package com.quetzaldestinations;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.runelite.api.Client;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.util.Text;

final class QuetzalMap
{
    static final int HIGHLIGHT_SCRIPT = 5011;
    static final int CLEAR_HIGHLIGHT_SCRIPT = 5012;

    final Widget icons;
    final List<Destination> destinations;

    private QuetzalMap(Widget icons, List<Destination> destinations)
    {
        this.icons = icons;
        this.destinations = destinations;
    }

    static QuetzalMap read(Client client, QuetzalDestinationsConfig config)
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

        boolean showLocked = config.showLockedDestinations();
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
                Destination destination = new Destination(icon, actions[0], name);
                if (showLocked || !destination.locked)
                {
                    destinations.add(destination);
                }
            }
        }
        destinations.sort(Comparator.comparing(destination -> destination.name, String.CASE_INSENSITIVE_ORDER));
        return destinations.isEmpty() ? null : new QuetzalMap(icons, destinations);
    }

    boolean matches(QuetzalMap other)
    {
        if (icons != other.icons || destinations.size() != other.destinations.size())
        {
            return false;
        }
        for (int i = 0; i < destinations.size(); i++)
        {
            Destination previous = destinations.get(i);
            Destination current = other.destinations.get(i);
            if (previous.icon != current.icon || previous.operation != current.operation
                || !previous.action.equals(current.action))
            {
                return false;
            }
        }
        return true;
    }

    static final class Destination
    {
        // The map's operation and hover scripts share the same eleven arguments.
        private static final int DESTINATION_OP_SCRIPT = 5013;
        private static final int UNLOCKED_ARG = 5;
        private static final int CURRENT_ARG = 11;

        final Widget icon;
        final String action;
        final String name;
        final String status;
        final boolean locked;
        final Object[] operation;

        Destination(Widget icon, String action, String name)
        {
            this.icon = icon;
            this.action = action;
            this.name = name;
            operation = icon.getOnOpListener();
            boolean hasState = hasMapScript();
            boolean current = hasState && Integer.valueOf(1).equals(operation[CURRENT_ARG]);
            locked = hasState && !current && Integer.valueOf(0).equals(operation[UNLOCKED_ARG]);
            status = current ? "Here" : locked ? "Locked" : "";
        }

        boolean canSelect()
        {
            return operation != null && status.isEmpty();
        }

        Object[] highlight()
        {
            return highlightArguments(HIGHLIGHT_SCRIPT);
        }

        Object[] clearHighlight()
        {
            return highlightArguments(CLEAR_HIGHLIGHT_SCRIPT);
        }

        private boolean hasMapScript()
        {
            return operation != null && operation.length == 12 && Integer.valueOf(DESTINATION_OP_SCRIPT).equals(operation[0]);
        }

        private Object[] highlightArguments(int script)
        {
            if (!hasMapScript())
            {
                return null;
            }

            Object[] arguments = operation.clone();
            arguments[0] = script;
            // Resolve the original source instead of letting CS2 substitute the sidebar row.
            arguments[1] = icon.getId();
            arguments[2] = icon.getIndex();
            return arguments;
        }
    }
}
