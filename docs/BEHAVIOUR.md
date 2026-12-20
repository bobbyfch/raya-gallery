# Behaviour matrix

One back gesture closes exactly one layer, topmost first. Patterns
follow Aves, Fossify, Ente, Immich, Google Photos and iOS Photos
(researched Dec 2026); Raya keeps the local-first parts and drops
accounts, cloud prompts and ads.

| Context | Back does | Then |
| --- | --- | --- |
| Keyboard open | System closes keyboard | Next back reaches the app |
| Menu / dialog / sheet | Closes it | Screen underneath stays |
| Marking (selection) anywhere | Cancels marking | Same grid, scroll kept |
| Search with query | Clears query | Next back returns to Timeline |
| Settings search | Clears search | Category list |
| Settings submenu | Up one level | Scroll position kept |
| Editor with unsaved changes | Asks: save copy / discard / keep editing | — |
| Viewer (info sheet open) | Closes sheet | Viewer stays |
| Viewer | Returns to origin grid, same photo | Scroll restored |
| Album detail / Trash / Cleanup / Collections | Cancels marking first, else pops route | Tools/Home |
| Tab other than Timeline | Returns to Timeline | Next back exits |
| Timeline root | Exits (system back-to-home) | — |

Other behaviour rules:

- Tap active tab again: scroll to top / pop to tab root.
- **Settings → Delete & Trash → Move to Trash without asking** skips only Raya’s prompt and defaults off. Android may still ask. Switching to No Trash turns the option off and leaves existing Trash intact. Permanent deletion and emptying Trash still require confirmation; collection contents have their own review.
- Permission denied keeps an explanatory empty state with a path
  to system Settings; partial (selected photos) access still works.
- Rotation and large font scale keep selection, query, editor
  state and scroll position (saveable state).
- TalkBack: selection state, badge meaning and tab selection are
  announced; touch targets stay at least 48dp.
