package com.quetzaldestinations;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.Point;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

final class QuetzalDestinationsOverlay extends Overlay
{
    private static final int HEADER_HEIGHT = 25;
    private static final int MARGIN = 4;
    private static final int ROW_HEIGHT = 14;
    private static final int ARROW_WIDTH = 20;
    private static final Color FRAME = new Color(0x30291F);
    private static final Color BORDER = new Color(0x746348);
    private static final Color ROW = new Color(0x3D3326);
    private static final Color ALT_ROW = new Color(0x453A2B);
    private static final Color HOVER_ROW = new Color(0x59462E);
    private static final Color GOLD = new Color(0xF5C475);
    private static final Color MUTED = new Color(0xDED0B8);
    private static final Color MARKER = new Color(0xFFE0A0);

    private final Client client;
    private final QuetzalDestinationsPlugin plugin;

    @Inject
    QuetzalDestinationsOverlay(Client client, QuetzalDestinationsPlugin plugin)
    {
        this.client = client;
        this.plugin = plugin;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setPriority(PRIORITY_HIGH);
        setMovable(false);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        Panel panel = plugin.readPanel();
        if (panel != null)
        {
            Point mouse = client.getMouseCanvasPosition();
            draw(graphics, panel, mouse.getX(), mouse.getY(), !client.isMenuOpen());
        }
        return null;
    }

    static void draw(Graphics2D graphics, Panel panel, int mouseX, int mouseY, boolean showHover)
    {
        if (showHover)
        {
            QuetzalMap.Destination hovered = panel.destinationAt(mouseX, mouseY);
            if (hovered != null)
            {
                drawMarker(graphics, hovered.icon.getBounds());
            }
        }

        Rectangle area = panel.bounds;
        graphics.setColor(FRAME);
        graphics.fill(area);
        graphics.setColor(BORDER);
        graphics.drawRect(area.x, area.y, area.width - 1, area.height - 1);
        graphics.drawLine(area.x + MARGIN, area.y + HEADER_HEIGHT - 2,
            area.x + area.width - MARGIN - 1, area.y + HEADER_HEIGHT - 2);

        graphics.setFont(FontManager.getRunescapeBoldFont());
        graphics.setColor(GOLD);
        String title = "Destinations";
        int titleWidth = graphics.getFontMetrics().stringWidth(title);
        graphics.drawString(title, area.x + (area.width - titleWidth) / 2, area.y + 16);
        if (panel.pageCount > 1)
        {
            drawArrow(graphics, panel.previous, false, panel.page > 0);
            drawArrow(graphics, panel.next, true, panel.page + 1 < panel.pageCount);
        }

        graphics.setFont(FontManager.getRunescapeSmallFont());
        FontMetrics font = graphics.getFontMetrics();
        for (int i = panel.first; i < panel.end; i++)
        {
            QuetzalMap.Destination destination = panel.map.destinations.get(i);
            Rectangle row = panel.row(i);
            boolean hovered = showHover && row.contains(mouseX, mouseY);
            graphics.setColor(hovered ? HOVER_ROW : (i % 2 == 0 ? ROW : ALT_ROW));
            graphics.fill(row);
            int baseline = row.y + (row.height - font.getHeight()) / 2 + font.getAscent();
            int right = row.x + row.width - 5;
            if (!destination.status.isEmpty())
            {
                graphics.setColor(MUTED);
                right -= font.stringWidth(destination.status);
                graphics.drawString(destination.status, right, baseline);
                right -= 6;
            }
            graphics.setColor(hovered ? MARKER : (destination.canSelect ? GOLD : MUTED));
            int left = row.x + 5;
            graphics.drawString(ellipsize(destination.name, font, right - left), left, baseline);
        }
    }

    private static String ellipsize(String text, FontMetrics font, int width)
    {
        if (font.stringWidth(text) <= width)
        {
            return text;
        }

        int length = text.length();
        while (length > 0 && font.stringWidth(text.substring(0, length) + "...") > width)
        {
            length--;
        }
        return text.substring(0, length) + "...";
    }

    private static void drawArrow(Graphics2D graphics, Rectangle button, boolean right, boolean enabled)
    {
        int x = (int) button.getCenterX();
        int y = (int) button.getCenterY();
        int direction = right ? 1 : -1;
        graphics.setColor(enabled ? GOLD : BORDER);
        graphics.fillPolygon(new int[]{x - 3 * direction, x + 3 * direction, x - 3 * direction},
            new int[]{y - 4, y, y + 4}, 3);
    }

    private static void drawMarker(Graphics2D graphics, Rectangle icon)
    {
        Rectangle marker = new Rectangle(icon);
        marker.grow(-4, -4);
        if (marker.isEmpty())
        {
            return;
        }

        graphics.setColor(FRAME);
        graphics.drawRoundRect(marker.x - 1, marker.y - 1, marker.width + 2, marker.height + 2, 8, 8);
        graphics.setColor(MARKER);
        graphics.drawRoundRect(marker.x, marker.y, marker.width, marker.height, 7, 7);
        graphics.drawRoundRect(marker.x + 1, marker.y + 1, marker.width - 2, marker.height - 2, 6, 6);
    }

    static final class Panel
    {
        final QuetzalMap map;
        final Rectangle bounds;
        final Rectangle previous;
        final Rectangle next;
        final Rectangle rows;
        final int first;
        final int end;
        final int page;
        final int pageCount;

        Panel(QuetzalMap map, Rectangle inventory, int requestedPage)
        {
            this.map = map;
            bounds = new Rectangle(inventory);
            bounds.grow(-MARGIN, -MARGIN);
            int availableRows = (bounds.height - HEADER_HEIGHT - MARGIN) / ROW_HEIGHT;
            pageCount = (map.destinations.size() + availableRows - 1) / availableRows;
            page = Math.max(0, Math.min(requestedPage, pageCount - 1));
            first = page * availableRows;
            end = Math.min(first + availableRows, map.destinations.size());
            rows = new Rectangle(bounds.x + MARGIN, bounds.y + HEADER_HEIGHT, bounds.width - 2 * MARGIN,
                (end - first) * ROW_HEIGHT);
            previous = new Rectangle(bounds.x + MARGIN, bounds.y + 1, ARROW_WIDTH, HEADER_HEIGHT - 3);
            next = new Rectangle(bounds.x + bounds.width - MARGIN - ARROW_WIDTH, previous.y,
                ARROW_WIDTH, previous.height);
        }

        Rectangle row(int index)
        {
            return new Rectangle(rows.x, rows.y + (index - first) * ROW_HEIGHT, rows.width, ROW_HEIGHT);
        }

        QuetzalMap.Destination destinationAt(int x, int y)
        {
            return rows.contains(x, y) ? map.destinations.get(first + (y - rows.y) / ROW_HEIGHT) : null;
        }
    }
}
