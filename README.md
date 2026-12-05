# Commander Ledger

Commander Ledger is the Fall 2026 CSCI 4420 project for tracking Magic Commander matches. Kotlin and Jetpack Compose run on Android. A Java gRPC server validates sessions and match results, stores shared data in MySQL, and retrieves card information from Scryfall. Android uses Room to preserve downloaded data and results waiting to sync.

## 1. Initialize MySQL

Use MySQL 8.4 and a fresh demo database. Run these scripts in order with an account that can create the schema and user.

1. [docker/commanderDBInit.sql](docker/commanderDBInit.sql)
2. [server/sql/001-match-rooms.sql](server/sql/001-match-rooms.sql)
3. [server/sql/002-match-results.sql](server/sql/002-match-results.sql)

The base script drops existing project tables. Initialize a disposable database for the demo and the integration test.

With Docker Desktop and Windows Command Prompt, you can run the three scripts automatically on an isolated database. Clone the repository, change to its root, and enter this on one line.

```cmd
docker run -d --rm --name commander-demo-db -p 127.0.0.1:3307:3306 -e MYSQL_ROOT_PASSWORD=commander-local-demo --mount "type=bind,source=%CD%\docker\commanderDBInit.sql,target=/docker-entrypoint-initdb.d/01-base.sql,readonly" --mount "type=bind,source=%CD%\server\sql\001-match-rooms.sql,target=/docker-entrypoint-initdb.d/02-rooms.sql,readonly" --mount "type=bind,source=%CD%\server\sql\002-match-results.sql,target=/docker-entrypoint-initdb.d/03-results.sql,readonly" mysql:8.4
docker logs --tail 40 commander-demo-db
```

Wait for `MySQL init process done. Ready for start up.` and then `ready for connections` on port 3306 inside the container. Windows connects through port 3307. This disposable container loses its data when stopped.

## 2. Start the Java server

Install JDK 17, open CMD in the repository's `server` directory, and run these commands. The Docker example above uses port 3307. Use port 3306 for a standard local MySQL installation.

```cmd
set "COMMANDER_DB_URL=jdbc:mysql://127.0.0.1:3307/commander?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true"
set "COMMANDER_DB_USER=server"
set "COMMANDER_DB_PASSWORD=commanderdb"
gradlew.bat run
```

Use your actual MySQL password if you changed the local demo password in the schema. Leave the terminal open after you see `Commander server listening on port 50051`. See the [server README](server/README.md) for the RPCs and database test.

## 3. Build and install Android

Open the `android` directory in Android Studio. Install Android SDK 37 and SDK Platform-Tools. The app defaults to `10.0.2.2` for an emulator. For USB, build with `127.0.0.1` and forward port 50051 on each phone.

From the `android` directory in a second CMD window:

```cmd
gradlew.bat assembleDebug -PcommanderServerHost=127.0.0.1
set "ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"
"%ADB%" devices -l
```

Enable USB debugging on each phone and approve the computer. Run these two lines for each phone, replacing `PHONE_SERIAL` with the serial shown by ADB.

```cmd
"%ADB%" -s PHONE_SERIAL reverse tcp:50051 tcp:50051
"%ADB%" -s PHONE_SERIAL install -r "app\build\outputs\apk\debug\app-debug.apk"
```

Repeat the `reverse` command after reconnecting a phone. For an isolated LAN demo, build with the server computer’s LAN address instead and allow incoming TCP 50051 on that private network. For a remote deployment, set `COMMANDER_TLS_CERT` and `COMMANDER_TLS_KEY` to the server’s PEM certificate chain and PKCS#8 private key. Build Android with `-PcommanderServerHost=YOUR_HOSTNAME -PcommanderServerTls=true`. The hostname must match a certificate trusted by Android. The default plaintext transport is for a local USB, emulator, or isolated-network demo.

## Two-device demo

1. Register two separate accounts. On the host, tap **Home → + → Create New Match** and copy the room code. On the guest, tap **Join Match** and enter the code.
2. Open **Match Room** and choose one commander on each phone. On the host, tap **Refresh room** and confirm the two selections.
3. On the host, select the winner. Optionally choose a **Most Valuable Card** for the winner and a **Losing Card** for each eliminated player. Tap **Submit match**.
4. Refresh **History** on both phones. Expand the match to see the participants, commanders, winner, and any optional cards. On Home, verify the win/loss chart, color-identity records, last commander, and Scryfall price availability.
5. Refresh **Leaderboard** on both phones and compare the shared standings. **My Commanders** displays the player’s commander records based on downloaded matches.

## Offline behavior

After an online sign-in, **Open saved profile offline** opens the last signed-in profile from the login screen on that device. Cached stats, leaderboard pages, completed matches, and the last room can be viewed without a server connection. Capture both commander selections by refreshing the room while connected before demonstrating offline submission.

If the host records a result and the server cannot be reached, Android saves the request in Room and retries while the app is running and signed in. After an app restart or session expiration, sign in with the same account to resume. Use **Sync results** on Home to trigger a retry. Results update the official history and standings after the server accepts them. A rejected result remains visible with the server’s explanation. New rooms, joining other players, and live card searches require a connection.

## Verify and present

Run `gradlew.bat test` from `server` and `gradlew.bat :app:testDebugUnitTest :app:assembleDebug` from `android`. See [the demo notes](DEMO.md) for the architecture and verification checklist.
