# Collaborative text example

Standalone demo of the [collaborative text module](../../modules/collabtext).
The `home/CollabDemo` page shows a shared text area with live cursors and selections.
Each browser connection gets its own user name. **More info**
describes the text chunks and cursor updates.

```sh
gradle :examples:collabtext:backend:run
```

In another terminal, start the frontend:

```sh
gradle :examples:collabtext:frontend:run
```

Open <http://localhost:4200/home/CollabDemo> in two browser windows and type in both.

To share on your local network, start the frontend with:

```sh
COLLABTEXT_HOST=0.0.0.0 gradle :examples:collabtext:frontend:run
```

Open `http://<your-machine's-LAN-IP>:4200/home/CollabDemo` on the host machine,
then use **Share** to copy the link or show its QR code. Devices on the same
network can join using that address if they can reach port 4200. Everyone who
can reach the demo edits the same text without signing in.
