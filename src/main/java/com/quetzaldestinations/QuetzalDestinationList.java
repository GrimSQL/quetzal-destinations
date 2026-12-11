package com.quetzaldestinations;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.runelite.api.Client;
import net.runelite.api.FontID;
import net.runelite.api.MenuEntry;
import net.runelite.api.widgets.JavaScriptCallback;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetType;
import net.runelite.client.callback.ClientThread;

final class QuetzalDestinationList
{
    private static final int WIDTH = 190;
    private static final int HEIGHT = 261;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_COUNT = 11;
    private static final int ROW_WIDTH = 157;
    private static final int TRACK_X = 166;
    private static final int TRACK_Y = 29;
    private static final int TRACK_HEIGHT = ROW_COUNT * ROW_HEIGHT;
    private static final int TRACK_WIDTH = 13;
    private static final int FRAME_COLOR = 0x40372B;
    private static final int BORDER_COLOR = 0x75634A;
    private static final int TEXT_COLOR = 0xFFB459;
    private static final int MUTED_COLOR = 0xDBCCB4;
    private static final int HOVER_COLOR = 0xFFFFFF;

    private final Client client;
    private final ClientThread clientThread;
    private final Widget parent;
    private final QuetzalMap map;
    private final boolean listHighlightsMap;
    private final boolean scrollToHighlightedRow;
    private final int x;
    private final int y;
    private final List<Widget> children = new ArrayList<>();
    private final Map<Integer, QuetzalMap.Destination> actions = new HashMap<>();
    private final Map<Widget, Row> visibleRows = new IdentityHashMap<>();

    private int scroll;
    private QuetzalMap.Destination hovered;
    private Widget mapHoverSource;
    private Widget highlightedIcon;

    QuetzalDestinationList(Client client, ClientThread clientThread, Widget parent, QuetzalMap map, int scroll,
        QuetzalDestinationsConfig config)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.parent = parent;
        this.map = map;
        listHighlightsMap = config.listHighlightsMap();
        scrollToHighlightedRow = config.scrollToHighlightedRow();
        x = Math.max(0, (parent.getWidth() - WIDTH) / 2);
        y = Math.max(0, (parent.getHeight() - HEIGHT) / 2);
        this.scroll = Math.min(scroll, maxScroll());
        draw();
    }

    boolean matches(Widget candidate, QuetzalMap current)
    {
        return parent == candidate && parent.getChild(children.get(0).getIndex()) == children.get(0) && map.matches(current);
    }

    boolean sameMap(QuetzalMap current)
    {
        return map.icons == current.icons;
    }

    int scroll()
    {
        return scroll;
    }

    void onMapHover(Widget source, boolean hovering)
    {
        // Sidebar hover runs the same script with a different source widget.
        if (source == null || source.getId() != map.icons.getId() || source.getIndex() < 0
            || map.icons.getChild(source.getIndex()) != source)
        {
            return;
        }
        if (hovering)
        {
            mapHoverSource = source;
        }
        else if (mapHoverSource == source)
        {
            mapHoverSource = null;
        }
    }

    void syncMapHover()
    {
        if (mapHoverSource == highlightedIcon)
        {
            return;
        }

        Widget previous = highlightedIcon;
        highlightedIcon = mapHoverSource;
        if (scrollToHighlightedRow && highlightedIcon != null && !visibleRows.containsKey(highlightedIcon))
        {
            for (int i = 0; i < map.destinations.size(); i++)
            {
                if (map.destinations.get(i).icon == highlightedIcon)
                {
                    scrollTo(i < scroll ? i : i - ROW_COUNT + 1);
                    return;
                }
            }
        }
        refreshRow(previous);
        refreshRow(highlightedIcon);
    }

    private void refreshRow(Widget icon)
    {
        Row row = visibleRows.get(icon);
        if (row != null)
        {
            row.highlight(icon == highlightedIcon || (hovered != null && hovered.icon == icon));
        }
    }

    private int maxScroll()
    {
        return Math.max(0, map.destinations.size() - ROW_COUNT);
    }

    void redirect(MenuEntry entry)
    {
        if (entry.getParam1() != parent.getId() || map.icons.isHidden())
        {
            return;
        }

        QuetzalMap.Destination destination = actions.get(entry.getParam0());
        if (destination != null && map.icons.getChild(destination.icon.getIndex()) == destination.icon
            && destination.icon.getOnOpListener() == destination.operation)
        {
            // Keep the native menu entry so the map handles the same action and permission checks as usual.
            entry.setParam0(destination.icon.getIndex())
                .setParam1(destination.icon.getId())
                .setItemId(destination.icon.getItemId());
        }
    }

    private void draw()
    {
        Widget background = rectangle(4, 3, 182, 255, FRAME_COLOR, true);
        background.setNoClickThrough(true);
        wheel(background);
        rectangle(4, 3, 182, 255, BORDER_COLOR, false);
        Widget title = text("Destination", 8, 4, 173, 23, TEXT_COLOR);
        title.setXTextAlignment(1);
        rectangle(8, 27, 172, 223, 0x201B14, false);

        for (int index = scroll; index < Math.min(scroll + ROW_COUNT, map.destinations.size()); index++)
        {
            addRow(map.destinations.get(index), index);
        }
        if (maxScroll() > 0)
        {
            addScrollbar();
        }
    }

    private void addRow(QuetzalMap.Destination destination, int index)
    {
        int rowY = TRACK_Y + (index - scroll) * ROW_HEIGHT;
        int stripe = index % 2 == 0 ? 0x42382B : 0x484035;
        Widget background = rectangle(9, rowY, ROW_WIDTH, ROW_HEIGHT, stripe, true);
        int color = destination.canSelect() ? TEXT_COLOR : MUTED_COLOR;
        Widget row = text(" " + destination.name, 9, rowY, ROW_WIDTH, ROW_HEIGHT, color);
        visibleRows.put(destination.icon, new Row(row, background, color, stripe));
        refreshRow(destination.icon);
        if (!destination.status.isEmpty())
        {
            Widget status = text(destination.status, 127, rowY, 34, ROW_HEIGHT, MUTED_COLOR);
            status.setFontId(FontID.PLAIN_11);
            status.setXTextAlignment(2);
        }

        Object[] highlight = listHighlightsMap ? destination.highlight() : null;
        if (highlight != null)
        {
            row.setOnMouseRepeatListener(highlight);
        }
        row.setOnMouseOverListener((JavaScriptCallback) event ->
        {
            hovered = destination;
            refreshRow(destination.icon);
        });
        row.setOnMouseLeaveListener((JavaScriptCallback) event ->
        {
            if (hovered == destination)
            {
                hovered = null;
            }
            refreshRow(destination.icon);
            clearHighlight(destination);
        });
        row.setHasListener(true);

        if (destination.canSelect())
        {
            row.setAction(0, destination.action);
            // Give the row a local op. MenuEntryAdded switches it to the real map op before a click.
            row.setOnOpListener((JavaScriptCallback) event -> {});
            actions.put(row.getIndex(), destination);
        }
    }

    private void clearHighlight(QuetzalMap.Destination destination)
    {
        Object[] clear = listHighlightsMap ? destination.clearHighlight() : null;
        if (clear != null)
        {
            clientThread.invokeLater(() ->
            {
                if (!map.icons.isHidden() && map.icons.getChild(destination.icon.getIndex()) == destination.icon)
                {
                    client.createScriptEventBuilder(clear).build().run();
                }
            });
        }
    }

    private void addScrollbar()
    {
        rectangle(TRACK_X, TRACK_Y, TRACK_WIDTH, TRACK_HEIGHT, 0x272016, true);
        Widget rail = rectangle(TRACK_X, TRACK_Y + 14, TRACK_WIDTH, TRACK_HEIGHT - 28, BORDER_COLOR, false);
        rail.setHasListener(true);
        rail.setOnClickListener((JavaScriptCallback) event ->
        {
            int available = TRACK_HEIGHT - 28;
            int destination = Math.round((float) event.getMouseY() * maxScroll() / available);
            requestScroll(destination);
        });
        int railHeight = TRACK_HEIGHT - 28;
        int thumbHeight = railHeight * ROW_COUNT / map.destinations.size();
        int thumbY = TRACK_Y + 14 + (railHeight - thumbHeight) * scroll / maxScroll();
        rectangle(TRACK_X + 2, thumbY, TRACK_WIDTH - 4, thumbHeight, 0x887453, true);
        addScrollButton(TRACK_Y, true);
        addScrollButton(TRACK_Y + TRACK_HEIGHT - 14, false);
    }

    private void addScrollButton(int buttonY, boolean up)
    {
        Widget button = rectangle(TRACK_X, buttonY, TRACK_WIDTH, 14, BORDER_COLOR, true);
        button.setHasListener(true);
        button.setOnClickListener((JavaScriptCallback) event -> requestScroll(scroll + (up ? -1 : 1)));
        for (int line = 0; line < 3; line++)
        {
            rectangle(TRACK_X + 5 - line, buttonY + (up ? 5 + line : 8 - line),
                3 + line * 2, 1, 0x211A10, true);
        }
    }

    private void wheel(Widget widget)
    {
        widget.setHasListener(true);
        widget.setOnScrollWheelListener((JavaScriptCallback) event -> requestScroll(scroll + event.getMouseY()));
        widget.setNoScrollThrough(true);
    }

    private void requestScroll(int requested)
    {
        clientThread.invokeLater(() -> scrollTo(requested));
    }

    private void scrollTo(int requested)
    {
        int offset = Math.max(0, Math.min(requested, maxScroll()));
        if (!children.isEmpty() && offset != scroll)
        {
            close();
            scroll = offset;
            draw();
        }
    }

    void close()
    {
        if (hovered != null)
        {
            // Removing a row does not generate a native mouse-leave event.
            clearHighlight(hovered);
            hovered = null;
        }
        Widget[] slots = parent.getChildren();
        if (slots != null)
        {
            for (Widget child : children)
            {
                int index = child.getIndex();
                if (index < slots.length && slots[index] == child)
                {
                    slots[index] = null;
                }
            }
            int length = slots.length;
            while (length > 0 && slots[length - 1] == null)
            {
                length--;
            }
            parent.setChildren(length == 0 ? null : Arrays.copyOf(slots, length));
        }
        children.clear();
        actions.clear();
        visibleRows.clear();
    }

    private Widget rectangle(int left, int top, int width, int height, int color, boolean filled)
    {
        return widget(WidgetType.RECTANGLE, left, top, width, height).setFilled(filled).setTextColor(color);
    }

    private Widget text(String label, int left, int top, int width, int height, int color)
    {
        return widget(WidgetType.TEXT, left, top, width, height)
            .setFontId(FontID.PLAIN_12).setTextColor(color).setTextShadowed(true)
            .setYTextAlignment(1).setText(label);
    }

    private Widget widget(int type, int left, int top, int width, int height)
    {
        Widget child = parent.createChild(-1, type);
        child.setPos(x + left, y + top).setSize(width, height);
        child.revalidate();
        children.add(child);
        return child;
    }

    private static final class Row
    {
        private final Widget label;
        private final Widget background;
        private final int textColor;
        private final int backgroundColor;

        Row(Widget label, Widget background, int textColor, int backgroundColor)
        {
            this.label = label;
            this.background = background;
            this.textColor = textColor;
            this.backgroundColor = backgroundColor;
        }

        void highlight(boolean highlighted)
        {
            label.setTextColor(highlighted ? HOVER_COLOR : textColor);
            background.setTextColor(highlighted ? 0x5C4D37 : backgroundColor);
        }
    }
}
