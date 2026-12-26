# Teaching Studio lesson format TS3 (v2.0)
UTF-8 text, one record per line. String fields are Base64 (standard alphabet, no wrapping) so titles/text/captions can contain any characters. Unknown trailing tokens on PAGE/OBJ lines are ignored by the parser, so future optional fields remain backward compatible. Page/object counts are sanity-checked on load; corrupt files are rejected without touching the original.

## Header (10 lines)
```
TS3
<id b64>
<title b64>
<subject b64>
<student b64>
<created epoch ms>
<updated epoch ms>
<current page index>
<page count>
<extra b64>          (e.g. "pdf:/path/to/original.pdf" for imported PDFs)
```

## Page line
`PAGE <bg> <bgColor ARGB int> <object count> <name b64> <bookmark 0/1> <rotation degrees>`
Backgrounds: white, black, green, custom, graph, engineering, ruled, dots, isometric, axes, polar, log.

## Object line + points line
```
OBJ <type> <color> <width> <alpha> <x> <y> <w> <h> <rot> <textSize> <locked 0/1>
    <shape b64> <text b64> <path b64> <point count>
    <groupId> <flipX> <flipY> <border> <caption b64> <cropL> <cropT> <cropR> <cropB> <extra b64>
<x,y,pressure;x,y,pressure;...>   (stroke points; empty line for other types)
```
Types: 0 stroke, 1 shape, 2 text, 3 image, 4 graph (text = expressions separated by `;`, extra = `xMin,xMax`).
Crop values are fractions 0–0.45 trimmed from each edge. GroupId 0 = ungrouped.

## Compatibility
- TS1 (v1.0/1.1: no student line) and TS2 (v1.2: student, no created/extra, shorter PAGE/OBJ lines) parse with defaults for new fields. Verified by automated tests with hand-built TS1/TS2 fixtures.
- Autosave: write `<id>.tmp`, re-parse to verify, rotate current `<id>.ts` to `<id>.bak`, then rename tmp into place. Loading falls back to `.bak` if the main file is unreadable. Old backups are only replaced after a verified new save.
- Exported `.teachingstudio` backups are this same format and remain portable. This schema is the documented basis for future Android/PC interchange; unsupported objects must be preserved or warned about, never silently dropped.
