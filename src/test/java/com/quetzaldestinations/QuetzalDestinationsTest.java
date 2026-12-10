package com.quetzaldestinations;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import net.runelite.api.Client;
import net.runelite.api.Menu;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.Point;
import net.runelite.api.events.PostMenuSort;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;

public final class QuetzalDestinationsTest
{
    private static final Rectangle INVENTORY = new Rectangle(540, 68, 190, 261);

    public static void main(String[] args) throws Exception
    {
        verifyInterface(InterfaceID.QuetzalMenu.ICONS, InterfaceID.TOPLEVEL, InterfaceID.Toplevel.SIDE);
        verifyInterface(InterfaceID.QuetzalwhistleMenu.ICONS, InterfaceID.TOPLEVEL_PRE_EOC,
            InterfaceID.ToplevelPreEoc.SIDEMODAL);
        verifyInterface(InterfaceID.QuetzalMenu.ICONS, InterfaceID.TOPLEVEL_OSRS_STRETCH,
            InterfaceID.ToplevelOsrsStretch.SIDEMODAL);
        if (args.length == 2)
        {
            writePreview(Path.of(args[0]), Path.of(args[1]));
        }
        System.out.println("Verified both Quetzal interfaces, three layouts, and original destination menu operations.");
    }

    private static void verifyInterface(int mapId, int layout, int sidebarId) throws Exception
    {
        Widget coast = icon(mapId, 0, "Sunset Coast", new Rectangle(320, 200, 46, 46), true, false);
        Widget alder = icon(mapId, 2, "<col=ff981f>Aldarin</col>", new Rectangle(245, 220, 46, 46), true, false);
        Widget current = icon(mapId, 3, "Hunter Guild", new Rectangle(50, 60, 46, 46), true, true);
        Widget locked = icon(mapId, 5, "Cam Torum Entrance", new Rectangle(200, 160, 46, 46), false, false);
        Widget decoration = icon(mapId, 6, null, new Rectangle(10, 10, 46, 46), true, false);
        List<MenuEntry> entries = new ArrayList<>();
        Menu menu = proxy(Menu.class, (unused, method, args) ->
        {
            switch (method.getName())
            {
                case "getMenuEntries":
                    return entries.toArray(new MenuEntry[0]);
                case "setMenuEntries":
                    entries.clear();
                    entries.addAll(Arrays.asList((MenuEntry[]) args[0]));
                    return null;
                case "createMenuEntry":
                    MenuEntry newEntry = menuEntry();
                    entries.add(newEntry);
                    return newEntry;
                default:
                    throw new AssertionError(method);
            }
        });

        Point[] mouse = {new Point(0, 0)};
        boolean[] visible = {true};
        boolean[] collapsed = {false};
        Widget icons = proxy(Widget.class, (unused, method, args) ->
        {
            switch (method.getName())
            {
                case "isHidden": return !visible[0];
                case "getDynamicChildren": return new Widget[]{coast, alder, current, locked, decoration};
                default: throw new AssertionError(method);
            }
        });
        Widget sidebar = proxy(Widget.class, (unused, method, args) ->
            method.getName().equals("isHidden") ? collapsed[0] : new Rectangle(INVENTORY));
        Client client = proxy(Client.class, (unused, method, args) ->
        {
            switch (method.getName())
            {
                case "getTopLevelInterfaceId": return layout;
                case "getRealDimensions": return new Dimension(765, 503);
                case "getWidget":
                    int id = (int) args[0];
                    return id == sidebarId ? sidebar : (id == mapId ? icons : null);
                case "getMenu": return menu;
                case "getMouseCanvasPosition": return mouse[0];
                case "isMenuOpen": return false;
                default: throw new AssertionError(method);
            }
        });

        QuetzalDestinationsPlugin plugin = new QuetzalDestinationsPlugin();
        Field field = QuetzalDestinationsPlugin.class.getDeclaredField("client");
        field.setAccessible(true);
        field.set(plugin, client);

        QuetzalDestinationsOverlay.Panel panel = plugin.readPanel();
        check(panel.end == 4, "Decorative map models must not appear in the list");
        check(panel.map.destinations.get(0).name.equals("Aldarin"), "Names must be plain and sorted");
        check(panel.map.destinations.get(1).status.equals("Locked"), "Locked site");
        check(panel.map.destinations.get(2).status.equals("Here"), "Current site");

        entries.add(menuEntry().setType(MenuAction.CANCEL));
        entries.add(menuEntry().setType(MenuAction.WALK));
        plugin.onPostMenuSort(new PostMenuSort());
        check(entries.size() == 2, "Menu outside the list must be unmodified");

        mouse[0] = center(panel.row(0));
        plugin.onPostMenuSort(new PostMenuSort());
        check(entries.size() == 2, "Only Cancel and the destination should remain inside the list");
        MenuEntry entry = entries.get(1);
        check(entry.getType() == MenuAction.CC_OP, "The client must receive a native widget operation");
        check(entry.getIdentifier() == 1 && entry.getParam0() == 2 && entry.getParam1() == mapId,
            "The original dynamic child must receive its first operation");

        BufferedImage image = new BufferedImage(750, 340, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        QuetzalDestinationsOverlay.draw(graphics, panel, mouse[0].getX(), mouse[0].getY(), true);
        graphics.dispose();
        Rectangle marker = alder.getBounds();
        check(image.getRGB(marker.x + marker.width / 2, marker.y + 4) == 0xFFFFE0A0,
            "The overlay should mark the hovered destination's original map icon");

        mouse[0] = center(panel.row(1));
        plugin.onPostMenuSort(new PostMenuSort());
        check(entries.size() == 1, "The locked destination must not have a travel action");

        mouse[0] = center(panel.row(2));
        plugin.onPostMenuSort(new PostMenuSort());
        check(entries.size() == 1, "The current site must not have a travel action");

        if (layout != InterfaceID.TOPLEVEL)
        {
            collapsed[0] = true;
            check(plugin.readPanel().bounds.x > 500, "A collapsed sidebar must still have a destination list");
        }

        visible[0] = false;
        check(plugin.readPanel() == null, "The list must disappear when the native map closes");
        entries.add(menuEntry().setType(MenuAction.WALK));
        plugin.onPostMenuSort(new PostMenuSort());
        check(entries.size() == 2, "A closed map must leave regular menu options unchanged");
    }

    private static void writePreview(Path screenshot, Path output) throws Exception
    {
        BufferedImage map = ImageIO.read(screenshot.toFile());
        int id = InterfaceID.QuetzalMenu.ICONS;
        String[] names = {"Aldarin", "Auburnvale", "Cam Torum Entrance", "Civitas illa Fortis",
            "Colossal Wyrm Remains", "Fortis Colosseum", "Hunter Guild", "Kastori", "Outer Fortis",
            "Quetzacalli Gorge", "Salvager Overlook", "Sunset Coast", "Tal Teklan", "The Teomat"};
        List<QuetzalMap.Destination> destinations = new ArrayList<>();
        for (int i = 0; i < names.length; i++)
        {
            String name = names[i];
            boolean unlocked = i != 4 && i != 5 && i != 7;
            Widget icon = icon(id, i, name, new Rectangle(208, 147, 46, 46), unlocked, i == 3);
            destinations.add(new QuetzalMap.Destination(icon, name, name));
        }

        QuetzalDestinationsOverlay.Panel panel =
            new QuetzalDestinationsOverlay.Panel(new QuetzalMap(null, destinations),
                new Rectangle(map.getWidth() + 10, map.getHeight() - 269, 190, 261), 0);
        Point mouse = center(panel.row(2));
        BufferedImage image = new BufferedImage(map.getWidth() + 210, map.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(0x28251E));
        graphics.fillRect(0, 0, image.getWidth(), image.getHeight());
        graphics.drawImage(map, 0, 0, null);
        QuetzalDestinationsOverlay.draw(graphics, panel, mouse.getX(), mouse.getY(), true);
        graphics.dispose();
        ImageIO.write(image, "png", output.toFile());
    }

    private static Point center(Rectangle bounds)
    {
        return new Point((int) bounds.getCenterX(), (int) bounds.getCenterY());
    }

    private static Widget icon(int id, int index, String name, Rectangle bounds, boolean unlocked, boolean current)
    {
        return proxy(Widget.class, (unused, method, args) ->
        {
            switch (method.getName())
            {
                case "getId": return id;
                case "getIndex": return index;
                case "getItemId": return -1;
                case "isHidden": return false;
                case "getBounds": return new Rectangle(bounds);
                case "getActions": return name == null ? null : new String[]{name};
                case "getOnOpListener":
                    return new Object[]{5013, id, index, 0, 0, unlocked ? 1 : 0, 0, 0, 0, 0, 0, current ? 1 : 0};
                default: throw new AssertionError(method);
            }
        });
    }

    private static MenuEntry menuEntry()
    {
        Map<String, Object> values = new HashMap<>();
        return proxy(MenuEntry.class, (entry, method, args) ->
        {
            String name = method.getName();
            if (name.startsWith("set"))
            {
                values.put(name.substring(3), args[0]);
                return entry;
            }
            return values.get(name.substring(3));
        });
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler)
    {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new AssertionError(message);
        }
    }
}
