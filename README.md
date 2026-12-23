# MusicSync

MusicSync is a Java desktop application for comparing a local music folder with a USB drive or another destination folder, and copying selected files to the destination.

**Version:** 0.1.0  
**Status:** Initial desktop application version

## Overview

MusicSync provides a graphical interface to:

- Compare two folders
- Filter files by extension
- Detect identical, modified, and missing files
- Select files or folders for synchronization
- Copy selected files to the destination
- Delete selected folders from the destination
- Cancel active scans or transfers

## Features

### Folder comparison

- Select a source folder and destination folder
- Browse folders directly from the interface
- Compare filenames, file sizes, modification times, or SHA-256 hashes
- Display identical, modified, and missing files in two parallel trees

### File filtering

- Filter files with comma-, semicolon-, or space-separated extensions
- Use `*` to include every file
- Extensions are case-insensitive
- Source and destination views use the same settings

### Synchronization

- Select individual files or complete folders
- View the number and size of selected files
- Display the available space on the destination drive
- Confirm before replacing destination files
- Verify copied files using SHA-256
- Preserve source modification timestamps
- Remove partial temporary files after copying

### Interface options

- Light and dark themes
- Flat folder navigation
- Persistent source, destination, extension, and theme preferences
- Progress bar and status messages
- Confirmation dialogs for copying and deletion
- Cancellation support for scans and transfers

## How synchronization works

The application uses modification time and file size by default.

When SHA-256 mode is enabled, files with the same size and modification time are not presumed to be identical unless their hashes match.

A transfer is performed through a temporary file and is verified against the source file before the temporary file replaces the destination file.

Folders that are nested inside or otherwise overlap the source and destination folders are rejected.

## Interface

The window contains:

- Source and destination folder selectors
- Extension filter
- SHA-256 and theme options
- Flat-navigation and parent-folder controls
- Source and destination folder trees
- Synchronization and deletion buttons
- Transfer progress and status information

### Status colors

- Green: files that are identical
- Amber: files that are present but different
- Red: files that are absent from the destination

## Requirements

- Java/JDK 25
- Maven
- JavaFX 25
- Windows as the primary supported platform

## Technology stack

- Java
- JavaFX
- AtlantaFX
- Maven
- Java NIO
- SHA-256
- Java Preferences API
- `jpackage`

## Getting started

1. Launch the application.
2. Select the local source folder.
3. Select the USB drive or destination folder.
4. Enter file extensions, such as `mp3,flac,jpg`.
5. Optionally enable SHA-256 comparison.
6. Click **Analyser**.
7. Review the comparison results.
8. Select files or folders to copy.
9. Click **Synchroniser**.
10. Confirm the transfer.

## Running with Maven

```batch
mvn javafx:run
```

## Building

### Maven package

```batch
mvn clean package
```

### Windows application

Run:

```batch
build.cmd
```

The script builds the Maven package, copies runtime dependencies, and uses `jpackage` to create:

```text
dist\MusicSync\MusicSync.exe
```

### macOS application

Run:

```bash
./build.sh
```

The script builds the Maven package, copies runtime dependencies, and uses `jpackage` to create:

```text
dist/MusicSync.app
```

### Manual build commands

```batch
mvn clean package dependency:copy-dependencies ^
  -DincludeScope=runtime ^
  -DoutputDirectory=target/package-input

copy /Y target\musicsync-0.1.0.jar target\package-input\
```

```batch
jpackage --type app-image --name MusicSync --input target/package-input --main-jar musicsync-0.1.0.jar --main-class musicsync.Launcher --dest dist --app-version 0.1.0 --add-modules java.desktop,java.logging,java.prefs,java.xml,jdk.unsupported
```

## Testing

The project includes `EngineTest.java`, a standalone engine test that creates temporary source and destination directories and verifies scanning, copying, replacement detection, and deletion.

```batch
java -ea -cp target/classes musicsync.EngineTest
```

This test does not use JUnit or a Maven test framework.

## Project structure

```text
src/main/java/musicsync/
├── Main.java
├── Launcher.java
└── Engine.java

src/test/java/musicsync/
└── EngineTest.java
```

- `Main.java`: JavaFX interface and application workflow
- `Launcher.java`: Application entry point for packaging
- `Engine.java`: Folder scanning, comparison, copying, and deletion
- `EngineTest.java`: Standalone integration test
- `pom.xml`: Maven dependencies and JavaFX configuration
- `build.cmd`: Windows build and packaging script

## Safety notes

- Destination deletion is recursive and does not apply the extension filter.
- The application asks for confirmation before deletion.
- Source and destination folders must be separate and cannot be nested inside one another.
- Symbolic links and special directory entries are excluded from scans.
- The application rejects symbolic-link traversal and paths outside the destination root.

## Known limitations

- No command-line interface
- No automatic synchronization schedule
- No cloud or network synchronization
- No metadata editing
- No two-way synchronization
- No built-in installer, only a Windows application image
- No license file is currently included
- No screenshots or documentation are currently included

## Language

The current user interface is in French.

## Configuration details

- Maven artifact: `musicsync`
- Maven version: `0.1.0`
- Java release: `25`
- JavaFX version: `25`
- AtlantaFX version: `2.0.1`
- Application title: `MusicSync USB 0.1 — Java`

## Contributing

Contributions are welcome. Please keep changes focused and include tests for scanning and file-transfer behavior.
