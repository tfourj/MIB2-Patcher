# Install options

`mib2-patcher/install.conf` on the SD card picks the modules and can hide the menu, for example to install only the Touchpad Cursor.
For the install itself, see the [main README](../README.md#install).

## Setting it up

Open `mib2-patcher/install.conf` on the card in a text editor and remove the `#` in front of the lines you want.

Only the Touchpad Cursor, without the menu:

```text
modules=touchcursor
menu=off
```

Button Remapper and Touchpad Cursor, with the menu. To add more modules, put their ids on the same line, separated by spaces:

```text
modules=buttons touchcursor
```

| Line | Does |
|---|---|
| `modules=<ids>` | Turns on the modules listed, separated by spaces, and turns every other module off. `none` turns them all off |
| `menu=off` | Hides the MIB2-Patcher soft key on MENU and its row in SETUP MMI. The modules keep running |
| `menu=on` | Shows the menu again |

| Module | Id |
|---|---|
| Button Remapper | `buttons` |
| Touchpad Cursor | `touchcursor` |
| Keep MMI Navigation | `navignore` |
| Cluster Song Title | `clustermedia` |

Then install as usual. The log shows the options it applied, like `modules: touchcursor on, the others off`.
If a line can't be read, the install stops before it changes anything.

## When it applies

The options apply at every install or update from a card that has them, after the jar is installed, and take effect after the MMI reboots.
They overwrite what the menu set for those modules, so leave the lines commented out to keep the menu's choices.
Module settings, such as the button functions, are not changed.
A module listed here is turned on even if it overlaps an installed Cluster Map.

## Without the menu

The jar on the unit still has every module, but a module that is off leaves its part of the MMI stock.
With `menu=off` the Update / Uninstall screen is gone too, so:

- **Update:** install the new version the same way as the first time, with M.I.B.
- **Change modules:** edit `install.conf` and install again. To get the menu back, set `menu=on`.
- **Uninstall:** set `PATCHER_RUN="uninstall"` in `mod/command.sh` and run it with M.I.B., then reboot.

The [kill switch](../README.md#kill-switch) works as before.
