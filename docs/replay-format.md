# Replay JSON version 1

Use a UTF-8 JSON object with integer `version` set to `1`, a nonblank `title`,
and an `entries` array. Each entry includes these fields.

| Field | Type | Meaning |
| --- | --- | --- |
| `atMs` | Integer | Milliseconds from the start of the session, 0–86,400,000 |
| `kind` | String | `parameter`, `signal` or `event` |
| `title` | String | Label in the app, up to 120 characters |
| `context` | String, optional | Display context, up to 160 characters |
| `detail` | String, optional | Expanded detail, up to 2,000 characters |
| `key` | String, for `parameter` | Stable identifier, up to 80 characters |
| `value` | String, for `parameter` | Display value and optional unit, up to 160 characters |

Place entries in ascending timestamp order. Entries with the same timestamp are
applied in array order. A parameter entry replaces the previous value for the
same key at its timestamp. Signal and event entries persist in their respective
lists. Session titles have a 120-character limit. The viewer accepts up to 2,000
entries and 1 MiB per document. The final timestamp defines the replay duration.

```json
{
  "version": 1,
  "title": "Synthetic measurement",
  "entries": [
    {
      "atMs": 0,
      "kind": "parameter",
      "key": "rsrp",
      "title": "SS-RSRP",
      "value": "-101 dBm"
    },
    {
      "atMs": 2000,
      "kind": "signal",
      "title": "Measurement Report",
      "context": "NR · RRC · Uplink"
    },
    {
      "atMs": 2000,
      "kind": "event",
      "title": "Measurement received"
    }
  ]
}
```

Use synthetic data in published samples. Check user-provided exports for device,
subscriber, network and location identifiers before sharing them.
