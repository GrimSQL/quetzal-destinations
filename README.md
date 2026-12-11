# Quetzal Destinations

Adds an alphabetical destination list over the inventory area while the Varlamore Quetzal map is open. It works with the map opened at a Quetzal landing site or from a whistle. Hover over a name to show the game's highlight on its map icon. Hover over a map icon to highlight the matching row and scroll it into view. Click an available row to travel. The list shows locked sites and your current site. Scroll with the mouse wheel or use the controls on the right to see more destinations.

Open the **Quetzal Destinations** settings in RuneLite to toggle **List highlights map**, **Map highlights list**, **Scroll to highlighted row**, and **Show locked destinations**. All four are enabled by default.

## Run locally

On Windows, open **Start Quetzal Destinations.cmd** with JDK 17 or newer installed. This opens a RuneLite development client with the plugin loaded. If another RuneLite client is already open, close it before starting the development client. Open the in-game Quetzal map in that client to use the list.

If your whistle flies directly to the Hunter Guild, turn on the in-game option for the whistle to open the transport interface.

## Build and verify

Run `gradlew.bat check jar` from the project directory. The jar is built in `build/libs/`. The verification covers the two map interfaces, three standard client layouts, hover script arguments, scrolling, and routing a row to the original map widget operation. An actual flight requires logging in and opening the map.
