# Organize in Raya

Open **Tools → Organize library** for on-device suggestions across visible albums. Raya explains matching album names, photo dates, screenshots, or videos. Creating a collection only stores references. To copy or move those files instead, choose a device folder to review exact sources, destination and conflicts first.


- **Albums** are real folders. Use **+ → New device folder**, choose a writable parent in Android’s folder picker, then name it. Raya supports folders inside Pictures or DCIM on internal storage and mounted SD cards, not cloud providers or storage roots.
- **Tools → Merge and organize folders** builds a plan from visible folders and individual items. Choose a destination, then merge sources into one folder or keep their subfolders. Review the paths and conflicts before applying. The Album options menu opens the same organizer.
- **Copy** keeps originals. **Move** stays on the same volume and asks Android before moving other apps’ files. A declined request or interrupted session can leave part of a plan applied: check the item counts and results. Raya does not overwrite an existing file or remove source folders on this screen.
- **Collections** use links. AI sources are an on-device metadata scan; a missing label is not proof of human origin. Inbox lets you review recent screenshots, downloads and received files without moving them. A missing folder link can be replaced explicitly; temporary unavailability does not delete the collection.
- **Versions** in photo details links copies actually exported and tracked by Raya. Existing edits from other apps are not guessed by filename or similarity. The source remains untouched.

## Quick review and batch edits

In You → Inbox, swipe or use the explicit check action to mark a file as reviewed. Undo restores the previous review state, not deleted files. Search supports tags, ratings, explicit dates/months, folder-derived origins, file sizes and format; saving an automatic collection uses the same query predicate. Camera origin means an indexed camera folder, not a camera model inferred from EXIF. AI source collections remain a separate metadata-driven view.

Select media and open the overflow menu: **Add tags** stores labels locally; **Batch file edits** creates numbered, verified copies in Pictures/Raya or Movies/Raya and skips occupied names, preserving original bytes. Date mode requests Android permission for the exact selected URIs and changes the MediaStore capture date (not embedded EXIF); a provider rescan may restore the embedded date. Each result reports verified, unchanged, conflict or failure. Limit 100 items, known file sizes and 4 GiB total for copy mode. Original-file mass rename is deliberately not offered unless provider-level collision/rollback guarantees can be established.

## Compatibility to verify

Raya targets Android 11 and newer. Test Android 11/12 shared media access, Android 13 split photo/video permissions, Android 14 and newer limited library access, and physical HyperOS/Samsung devices with their provider handling. Test a mounted/unmounted SD card, cancel/deny, duplicate names, unavailable or empty directories, and a 10,000-item plan. App behavior was not assumed from the Android version alone.

[Android Storage Access Framework](https://developer.android.com/training/data-storage/shared/documents-files) · [Android shared media](https://developer.android.com/training/data-storage/shared/media)
