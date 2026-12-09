# Notes

Local-first Android note-taking app inspired by Obsidian, built with Kotlin and Jetpack Compose (Material 3). Package: com.example.notes

## Features
- Home screen with search bar, note list and FAB to create a note
- Editor with title field and Markdown text editor, toggleable rendered preview (headings, bold, italic, lists, code, blockquotes)
- Wikilinks: tap a link in preview to open that note, or create it if missing. Use [[Note Title]] syntax, optionally [[Note Title|Alias]]
- Backlinks section under each note showing notes that link to it
- Notes stored locally as .md files in filesDir/notes, no internet permission, no backend
- Autosave while typing (debounced 600ms)
- Delete note with confirmation dialog
- Dark theme by default, dynamic color on Android 12+

## Build
Run gradle assembleDebug --no-daemon with JDK 17 and Gradle 8.9. The debug APK is produced at app/build/outputs/apk/debug/app-debug.apk
