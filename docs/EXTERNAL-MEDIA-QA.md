# Open with — Android 11 and later

Raya resolves a single granted local content URI for Open with (VIEW). Share uses review and explicit copy operations. Direct VIEW never asks for broad media access. An unsupported codec can be retried or sent to another installed viewer; not every registered container is decodable on every phone. No network playlists, direct HTTP URLs, or broad wildcard VIEW registration.

| API | Validation target |
| --- | --- |
| 30–32 | Scoped storage; temporary URI from Files/Downloads, JPEG/PNG/GIF/WebP/HEIF, DNG embedded preview, H.264/VP8/VP9 as device supports. |
| 33 | Granular image/video permission independent from URI grant. |
| 34+ | Partial media access changes do not widen incoming URI scope. Baseline AVIF support, optional HDR/bit-depth and video codec support depend on device. |
| All supported | MP4/MKV/WebM/MOV/3GP/TS and other recognized containers route to local playback; unsupported streams show an error and alternate app action. Reopen, cancel, expired grant, malformed type/playlist, multiple share, edit draft, app lock, orientation and Back. |

Physical-device acceptance: install on API 30, 32, 33, 34, the latest available Android and OEM launchers (including HyperOS). Open from Files, system photo picker, and representative file managers; repeat with gallery permission denied, partial, full, and revoked. Verify no source mutation without explicit permission, no cached external pixels after grant loss, and no duplicate viewer route. Measure cold first-frame time and scrolling against an identical local library. Source tests do not establish hardware codec coverage or the fastest app claim.

Sources: [Android supported media formats](https://developer.android.com/media/platform/supported-formats), [Media3 formats](https://developer.android.com/media/media3/exoplayer/supported-formats), [Receiving shared data](https://developer.android.com/develop/ui/compose/sharing/receive), [Intent filters](https://developer.android.com/training/basics/intents/filters).
