# NAVIGNORE

Keeps the **MMI navigation** running when **Apple CarPlay** starts a route.

| You do | Before | After |
|---|---|---|
| Start a route in CarPlay while the MMI navigation guides | The MMI ends its route, the cluster shows the compass | The MMI route and the cluster map keep running |
| Phone call or Siri in CarPlay | The HMI knows CarPlay has the phone or speech | Also hidden from the HMI, like M.I.B.'s NavActiveIgnore (see [How it works](#how-it-works)) |

> [!WARNING]
> Tested on one car, an A6 C7 with `MHI2_ER_AU57x_K3663_1`. See [Safeguards](../../README.md#safeguards) before installing.

## Requirements

- Not together with M.I.B.'s NavActiveIgnore, which replaces the same class. The installer refuses to run while that is on.

Install it as described in the [main README](../../README.md#install).

## How it works

CarPlay tells the HMI which app states the iPhone owns (navigation, phone, speech) in `org.dsi.ifc.carplay.AppState` objects.
When the iPhone takes navigation, the MMI ends its own route guidance.
The patched `AppState` returns unknown (0) from `getAppStateID()` and `getOwner()`, so the HMI never sees the iPhone take an app state over. The fields keep the real values.

This is how M.I.B.'s NavActiveIgnore for Audi works too, built here for this firmware and checked against its `lsd.jxe`.
Because every app state is hidden, the HMI also doesn't see CarPlay take the phone or speech; watch for side effects in calls or Siri. Android Auto isn't covered.
More in [FINDINGS.md](FINDINGS.md).
