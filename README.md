# Commander Ledger

Commander Ledger is the Fall 2026 CSCI 4420 final project for tracking Magic Commander matches. The Android app and Java server communicate over gRPC. The server stores match results in MySQL and retrieves card data and available daily prices from Scryfall.

## 1. Initialize MySQL

Start MySQL 8.4. In MySQL Workbench or the MySQL command-line client, run these scripts in order using an account that can create databases and tables.

1. [docker/commanderDBInit.sql](docker/commanderDBInit.sql)
2. [server/sql/001-match-rooms.sql](server/sql/001-match-rooms.sql)
3. [server/sql/002-match-results.sql](server/sql/002-match-results.sql)

Run the base script on a fresh demo database because it drops existing project tables. Run both migrations before starting the server.

## 2. Start the Java server

Use JDK 17. From the `server` directory, run these commands in PowerShell.

```powershell
$env:COMMANDER_DB_URL = 'jdbc:mysql://127.0.0.1:3306/commander?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:COMMANDER_DB_USER = 'server'
$env:COMMANDER_DB_PASSWORD = Read-Host 'Local MySQL password'
.\gradlew.bat run
```

Use the password for the MySQL `server` account created by the base script. The server listens on port 50051. See the [server README](server/README.md) for tests and individual RPCs.

## 3. Run Android

Open the `android` directory in Android Studio with Android SDK 37. The app defaults to `10.0.2.2` for an emulator on the same computer as the server.

For two physical devices, connect both to the server computer's network and build with the server's LAN address. From the `android` directory, replace the example IP and run the following command.

```powershell
.\gradlew.bat assembleDebug -PcommanderServerHost=192.168.1.25
```

Install `android/app/build/outputs/apk/debug/app-debug.apk` on both devices. The server computer must allow connections to port 50051 from those devices.

## Two-device demo

1. Sign in with a different account on each device. On the host, choose **Create New Match** and share the room code. On the guest, choose **Join Match** and enter it.
2. Open **Match Room** on each device and select a commander for that player. Give the host the full roster with **Refresh room**.
3. On the host, select the winner and choose **Submit match**. On the guest, choose **Refresh room** to see the saved winner.
4. Open **History** on both devices and expand the completed match. Confirm its players, commanders, and winner. Return to Home to see the updated stats.

The app caches player profiles in Room. The Java backend supports match history, leaderboard pages, and Scryfall pricing through the [shared gRPC contracts](proto/README.md).
