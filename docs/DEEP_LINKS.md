# Deep links

Actua opens two lists from outside the app, for Tasker, home-screen shortcuts, notification actions and other automation. Android-only; Actual has no equivalent, and the format follows the Actuali links added in [Actuali #920](https://github.com/MattFaz/actuali/pull/920).

| Link | Opens |
| --- | --- |
| `actua://uncategorized` | The Uncategorized transactions list |
| `actua://tag/<name>` | The transactions that carry that tag |

- Tag names match without regard to case, and a leading `#` is optional: `actua://tag/holiday`, `actua://tag/%23holiday` and `actua://tag/Holiday` all open `#holiday`. If two tags differ only by case, an exact match wins.
- An unknown tag only opens the app and changes nothing.
- A link only navigates. It never writes data and carries no token or amount; unknown hosts, extra path segments or malformed text are ignored.
- With a budget closed, the link lands on the connection screen. With the app lock on, the link is applied after unlocking.
- `actua://oidc-complete` (login) and `actualbudget://localhost` (bank sync return) are separate and unchanged.

Tasker: use *Send Intent* with Action `android.intent.action.VIEW`, Data `actua://uncategorized`, Target `Activity`.
`adb shell am start -a android.intent.action.VIEW -d "actua://tag/holiday"` does the same from a computer.
