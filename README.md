# Scribble Party

A Skribbl-style drawing & guessing game for you and your friends, with a **different scoring system**.
Java 17 + Spring Boot backend, React + Vite frontend. No accounts, no database — create a room, share a code, play.

## The scoring (the main difference)

| Action | Points |
| --- | --- |
| Correct guess | `round((40 + 60 × time-left-fraction) × streak multiplier)` → **40–100 base**, up to **200** with a full streak |
| Wrong guess | **−15**, and your streak resets to 0 |
| Drawer, per correct guess | `round((20 + 60 × speed) × (1 + 0.05 × (correct guessers − 1)))` → **20–80+** points |
| Clean sweep (everyone guessed in the round) | **+100** for the drawer |
| Drawer skips a word | **−10** (2 skips per round by default) |

**Streak:** each correct guess in a row adds **+20%**, capped at **×2**. It carries across rounds, but a wrong
guess — or finishing a round without guessing — resets it.

**Why the drawer is rewarded for fast guesses:** a quick correct answer means the drawing was clear, so the
drawer earns up to 80 points for that guess instead of a flat reward. Fast rounds with many correct guessers
stack a small crowd bonus, and a clean sweep adds 100.

All rules live in `backend/src/main/java/com/scribble/game/Scoring.java` and are exposed at `GET /api/scoring`
so the UI never drifts from the server.

## Our link

| Where | Link |
| --- | --- |
| On this PC | `http://localhost:8080` |
| Same Wi‑Fi | `http://<your-LAN-IP>:8080/?room=CODE` (find the IP with `ipconfig`) |
| WhatsApp / anywhere | Run `share-online.cmd` and copy the `https://....trycloudflare.com` URL it prints, then open it and click **WhatsApp ↗** to send the final `?room=CODE` link |

**There is no permanent public URL with this setup.** Cloudflare quick tunnels are temporary: the address changes every run and stops working when you close the tunnel (Ctrl+C) or the PC/session shuts down. The earlier test link `https://finish-product-dressing-paperbacks.trycloudflare.com` has expired.

To get a fresh shareable link:

```powershell
.\share-online.cmd
# copy: https://random-name.trycloudflare.com
# open it in your browser → create room → click "Share on WhatsApp"
```

The WhatsApp button automatically uses the URL you are currently visiting, so it will include the public address and your room code.

## Quick start (Windows)

1. Install **Java 17+** and **Node.js 18+**.
2. Double-click **`play.cmd`** (or run `.\play.cmd` in PowerShell).
3. Open <http://localhost:8080> in your browser.
4. Enter a nickname → **Create room** → share the invite link (or the 5-letter code) with friends.

The script builds the React app, packages the Spring Boot jar, and starts everything on port **8080**.

### Play with friends on your LAN

- Everyone must be on the **same Wi‑Fi / network**.
- Find your PC's LAN IP: `ipconfig` → look for **IPv4 Address** (e.g. `192.168.1.23`).
- Share `http://192.168.1.23:8080/?room=YOURCODE`.
- If friends cannot connect, allow **port 8080** in Windows Firewall for Java.

### Share on WhatsApp (friends anywhere, not just same Wi‑Fi)

1. Keep `play.cmd` running.
2. In a **second** terminal run **`.\share-online.cmd`**. It downloads `cloudflared` once (no signup needed).
3. Copy the public URL it prints, e.g. `https://random-name.trycloudflare.com`, and open it in your browser.
4. Create/join your room there, then click **Share on WhatsApp** in the top bar, lobby, or game screen.
   The button pre-fills a message with the room code and the public link.
5. Press **Ctrl+C** in the tunnel window when you finish playing.

The invite link is built from whatever URL you are using, so LAN mode stays private and tunnel mode becomes
publicly reachable. Tunnels are temporary — a new run gives a new URL.

### Run parts manually

```powershell
# Terminal 1 — backend
cd backend
$env:JAVA_HOME = (Get-Item (Get-Command java).Source).Directory.Parent.FullName
.\mvnw.cmd spring-boot:run

# Terminal 2 — React dev server (hot reload, proxies /ws and /api to :8080)
cd frontend
npm install
npm run dev
```

Dev UI is at <http://localhost:5173>. For a single LAN URL, use `npm run build` and let Spring Boot serve
`frontend/dist` on port 8080 (that is what `play.cmd` does).

## How to play

- The **host** sets rounds (5–16), seconds per round (60–120) and drawer skips (0–3), then starts.
- Players take turns drawing. The drawer sees the secret word; everyone else sees `___ ___`.
- Type guesses into the chat. Press **Enter** to send. One correct guess per player per round.
- Hints reveal letters at halfway and three-quarters of the timer.
- The round ends when time runs out, everyone guesses, the drawer leaves, or the host presses **Next round**.
- **Look scoring rules** in the top bar at any time.

Refreshing the page reconnects you to the same room using a player id stored in your browser.

## Project layout

```
backend/
  src/main/java/com/scribble/
    game/          Scoring, WordBank, Room, Player, Settings
    service/       GameService — rooms, WebSocket protocol, game loop
    websocket/     GameWebSocketHandler
  src/main/resources/application.properties
frontend/
  src/components/  Home, Lobby, Game, DrawingCanvas, Chat, Scoreboard, ScoringPanel
  src/net/socket.js
```

## Customise it

- **Scoring:** edit constants/methods in `Scoring.java`.
- **Words:** add to the array in `WordBank.java`.
- **Default settings:** edit `Settings.java`.
- **Port:** change `server.port` in `application.properties` (and the Vite proxy target in `vite.config.js`).
- **Room lifetime:** rooms are in memory and disappear when the server stops or everyone leaves.

## Quick verification

```powershell
curl http://localhost:8080/api/health
curl http://localhost:8080/api/scoring
```
