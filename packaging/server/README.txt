WorldSim server
===============

A world for friends to join. Nothing else needs to be installed: Java is included in the "runtime"
folder.

Start it
  macOS or Linux:  ./start-server.sh --seed 1 --speed 5
  Windows:         start-server.bat --seed 1 --speed 5

  --seed <n>        world seed (default 1)
  --port <n>        TCP port to listen on (default 47200)
  --speed <1|2|5>   days per second, fixed for the whole game (default 1)
  --password <text> players must give this password (default: none)
  --help            show this help

The server prints "listening on port 47200" when it is ready, logs every join and leave, and stops
with Ctrl-C. A world lives only while the server runs.

Let friends in
  Players type your address in the game's "Join a friend's world" box (address:port, for example
  192.168.1.20:47200). On the same network use the computer's local address. Over the internet,
  forward TCP port 47200 on your router to this computer and allow it in the firewall. The
  connection is not encrypted; use a password to keep strangers out.

If macOS says the files cannot be opened because the developer cannot be verified (they were
downloaded from the internet), run this once in the folder, then start the server again:
  xattr -dr com.apple.quarantine .
