# Deploying Kitchen Companion on a VM (IP only, no domain)

This guide deploys the app to a Linux VM that has only an IP address and no domain name.
Three containers run on the VM with Docker Compose:

| Container  | What it does                                                        |
|------------|---------------------------------------------------------------------|
| `db`       | PostgreSQL that stores the data                                     |
| `backend`  | the Spring Boot backend on port 8081 (reachable only inside Docker) |
| `frontend` | Caddy: serves the Angular app on port 80 and forwards `/umlp/api` to the backend |

You don't build anything yourself. On every push to `dev`, the CI pipeline builds both app images and
pushes them to the git.nrw GitLab container registry:

- `registry.git.nrw/monticore/umlp-anwendungen/montigem-pipeline/kitchencompanion_backend:latest`
- `registry.git.nrw/monticore/umlp-anwendungen/montigem-pipeline/kitchencompanion_frontend:latest`

The VM pulls them from there. **These images contain the latest `dev`**, not your local changes or
unmerged branches. To deploy those, see [Deploying a local build](#appendix-deploying-a-local-build).

> **No HTTPS:** without a domain, Let's Encrypt can't issue a certificate, so the app runs over plain HTTP.
> Logins and passwords cross the network unencrypted. That's acceptable only on a trusted internal network or VPN.

Placeholders used below:

- `<IP>`: the VM's IP address, e.g. `134.130.1.2`
- `<user>`: your SSH user on the VM
- `<GITLAB_DEPLOY_TOKENNAME>` / `<GITLAB_TOKEN>`: a GitLab deploy token for the registry (name and token value),
  with at least the `read_registry` scope
Everything the VM needs is in the folder [`deploy/`](deploy):

| File | What it does |
|---|---|
| `docker-compose.yml` | defines the three containers; holds no secrets and needs no editing |
| `setup.sh` | asks for the app's address and the admin password, generates the database password, writes them to `.env` |
| `start.sh` | pulls the latest images and (re)starts the app |
| `users.sql` | adds users (a template to fill in with the real users) |
| `offers.sql` | adds offers (already contains the current kitchen products) |
| `run-sql.sh` | runs one of these SQL files against the database, stopping the backend meanwhile |

**Apart from copying the files (step 4), every command runs on the VM**, in an SSH session. Nothing runs in Docker Desktop on your own machine.

---

## 1. Connect to the VM

From any terminal on your machine (PowerShell, VS Code terminal, ...):

```bash
ssh <user>@<IP>
```

## 2. Install Docker (once)

These commands are for Ubuntu/Debian; for other distributions see https://docs.docker.com/engine/install/

```bash
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
exit          # log out and back in so the group change takes effect
```

Check that it worked:

```bash
ssh <user>@<IP>
docker compose version
```

> This installs the current `docker compose` (with a space). The older standalone `docker-compose`
> (with a hyphen) takes the same options. If one of them says "command not found", use the other.

Open port **80/tcp** if the VM has a firewall:

```bash
sudo ufw allow 80/tcp     # only if ufw is active (check with: sudo ufw status)
```

Port 80 may also be blocked by a firewall outside the VM (e.g. the cloud provider or the university network).
If you're unsure, ask whoever gave you the VM.

## 3. Log in to the GitLab registry (once)

```bash
docker login -u <GITLAB_DEPLOY_TOKENNAME> registry.git.nrw
```

Paste `<GITLAB_TOKEN>` when it asks for the password. Docker saves the login in `~/.docker/config.json`
on the VM, so you only do this once.

> Don't pass the token as `-p <GITLAB_TOKEN>` on the command line, because it would end up in the shell history.

## 4. Copy the deployment files to the VM (once)

On **your machine**, from the repository root:

```powershell
ssh <user>@<IP> mkdir -p kitchencompanion
scp examples/kitchencompanion/deploy/docker-compose.yml examples/kitchencompanion/deploy/setup.sh examples/kitchencompanion/deploy/start.sh examples/kitchencompanion/deploy/run-sql.sh examples/kitchencompanion/deploy/users.sql examples/kitchencompanion/deploy/offers.sql <user>@<IP>:~/kitchencompanion/
```

## 5. Set up the address and passwords (once)

On the VM:

```bash
bash ~/kitchencompanion/setup.sh
```

It asks for two things:

- **Address:** the URL you'll type in the browser. Press Enter to accept the suggested `http://<IP>`.
  It must match the browser's URL exactly, otherwise the backend rejects the connection.
- **Admin password:** the password the admin logs in with, typed twice. The input stays hidden and doesn't end up in the shell history.

It then generates a random database password and saves everything in `~/kitchencompanion/.env`,
readable only by your user. Nobody needs to know the database password; only the backend uses it.

To change the address or the admin password later, run `setup.sh` again and then `start.sh`.
The database password is kept on purpose: Postgres only reads it when it creates the database.

Optional: if the app should send emails, add the mail settings to the backend's `environment` in `docker-compose.yml`
(`mailAbsender`, `mailPassword`, and the `mail.*` properties read in `backend/src/main/java/kitchencompanion/MailService.java`).

## 6. Pull the images and start the app

On the VM:

```bash
bash ~/kitchencompanion/start.sh
```

It runs these commands in `~/kitchencompanion`, using `docker-compose` if `docker compose` isn't installed:

```bash
docker pull registry.git.nrw/monticore/umlp-anwendungen/montigem-pipeline/kitchencompanion_backend:latest
docker pull registry.git.nrw/monticore/umlp-anwendungen/montigem-pipeline/kitchencompanion_frontend:latest

docker compose down
docker compose create --force-recreate --no-build
docker compose up --no-recreate --no-build --detach
```

The registry login (step 3) isn't in the script, so the token isn't stored in a file on the VM.

Check that everything runs:

```bash
cd ~/kitchencompanion              # docker compose only works in the folder with docker-compose.yml
docker compose ps                  # all three should be "running" / "healthy"
docker compose logs -f backend     # watch the startup, Ctrl+C to stop following
```

Open **http://\<IP\>** in your browser.

## 7. Add the initial data (once)

With `deploy=true` the app starts **empty**: no offers and no users. The app has no page to create offers,
so they come from [`deploy/offers.sql`](deploy/offers.sql). Users come from [`deploy/users.sql`](deploy/users.sql),
or can be created in the app (Admin > Create user).

Both files are run with `run-sql.sh`. It stops the backend (which keeps the data in memory and wouldn't notice
changes made in the database), runs the file in one transaction (on an error nothing is changed), and starts the
backend again.

First wait until the backend has started once (`cd ~/kitchencompanion && docker compose logs backend`);
it creates the tables on its first start. The order of the two files doesn't matter.

### Offers

`offers.sql` already contains the current kitchen products
(Kaffee, Wasser, Cola/ Zero, Mate, Erdnüsse, Müsli-/ Fruchtriegel, Instant Nudeln).

1. Optional: adjust names, prices or the list in `nano ~/kitchencompanion/offers.sql`
   (columns: unique name, price in euros, `true`/`false` in stock, `DRINK`/`SNACK`, image path).
   A new image must be bundled with the frontend (`frontend/config/src/assets/images/`) or be a full `https://` URL.
2. Run it:

   ```bash
   bash ~/kitchencompanion/run-sql.sh offers.sql
   ```

It rejects unknown product types, negative prices and names listed twice, and skips offers whose name already exists.
It ends with a summary like `offers_added 7 | skipped_already_existing 0 | offers_total 7 | tallies_added 28`.
To change an existing offer later (price, in stock), use the admin page in the app.

### Users

1. On the VM, open `nano ~/kitchencompanion/users.sql` and replace the example rows with the real users
   (name, last name, unique nickname, starting balance, unique email, role `USER`/`VIP`/`HIWI`/`EXTRA`/`ADMIN`).
   Keep real names and emails out of the repository.
2. Run it:

   ```bash
   bash ~/kitchencompanion/run-sql.sh users.sql
   ```

It refuses to run while the example rows (emails `@example.com`) are still there, rejects unknown roles and
nicknames or emails listed twice, and skips users whose nickname or email already exists. It ends with a summary
like `users_added 12 | skipped_already_existing 0 | users_total 12 | tallies_added 168`.

### Tallies

Every user has, per in-stock offer, two tally rows (current and previous count). Both scripts create them:
`users.sql` for the new users and all existing offers, `offers.sql` for the new offers and all existing users.
Both files can be run again at any time; to add someone or something later, add a row and run the file again.

> **Don't insert rows by hand with your own IDs.** MontiGem assigns IDs from a counter in the table
> `__internal_key_value__` (`k = 'gemid'`). The scripts take their IDs from there and move the counter forward;
> hand-picked IDs would sooner or later clash with IDs the backend assigns. If you write your own SQL, use
> `users.sql` or `offers.sql` as the template and run it with `bash run-sql.sh yourfile.sql`, so the backend
> is stopped while the data changes.

## Updating to a new version

Once the pipeline on `dev` has finished, connect to the VM and run `bash ~/kitchencompanion/start.sh` again.
The data survives because it's stored in `~/kitchencompanion/db_data`, not in the containers.

> **Data model changes are not migrated.** The backend creates the database tables itself on its first start
> (from the schema generated out of `models/KitchenCompanion.umlp`) and skips that step on every later start
> (log: `Skipping initSchema since the database is already initialized`). There's no SQL script to run.
> But if a new version changes the data model (a new attribute, class or association in `KitchenCompanion.umlp`),
> the existing tables keep the old structure, and the new backend may fail with SQL errors.
> Updates that only change code or the GUI are not affected.
>
> - **No real data yet:** reset the database. This **deletes all data**:
>   ```bash
>   cd ~/kitchencompanion && docker compose down && sudo rm -rf db_data && bash start.sh
>   ```
> - **Real data:** make a backup (see [Backup](#backup)), compare the old and new generated schema, and change
>   the tables by hand with SQL (`ALTER TABLE ...`) before starting the new version.

## Troubleshooting

| Symptom | Likely cause |
|---|---|
| `docker pull` says `unauthorized` / `denied` | Not logged in (step 3), wrong token, or the token lacks `read_registry` |
| `docker pull` says `manifest unknown` / `not found` | Typo in the image name, or the pipeline hasn't published the image yet |
| Browser can't connect at all | Port 80 blocked (VM firewall or the network in front of it), or the `frontend` container isn't running (`docker compose ps`) |
| `start.sh` says `.env not found`, or compose says `missing in .env` | `setup.sh` hasn't run yet (step 5) |
| Page loads, but no data / spinner forever | Websocket rejected: the address in `.env` doesn't exactly match the browser URL. Run `setup.sh` again with the exact URL, then `start.sh` |
| Backend can't connect to the database after `.env` was lost or recreated | The database still has the old password. Restore the old `.env`; otherwise only deleting `db_data` helps (**deletes all data**) |
| `docker compose` says `no configuration file provided: not found` | You're not in `~/kitchencompanion`. Run `cd ~/kitchencompanion` first |

Show the logs of every container: `cd ~/kitchencompanion && docker compose logs --tail=200`

## Inspecting the database

The database is PostgreSQL in the `db` container. Its port is not published, so it can't be reached from outside the VM.

> **Look, don't change.** The backend keeps the data in memory and doesn't notice changes made directly in the
> database. Put changes in an SQL file and run it with `bash run-sql.sh yourfile.sql` (see [step 7](#7-add-the-initial-data-once)).

### With psql on the VM

`psql` runs inside the container and connects locally, so it doesn't ask for a password:

```bash
cd ~/kitchencompanion
docker compose exec db psql -U admin umlpdb
```

Useful commands at the `umlpdb=#` prompt:

| Command | What it does |
|---|---|
| `\dt` | list all tables |
| `\d <table>` | show a table's columns |
| `SELECT * FROM <table> LIMIT 20;` | show some rows |
| `\x` | switch to vertical output for wide rows (again to switch back) |
| `\q` | quit |

> **Quote the table `"user"`.** `user` is a reserved word in PostgreSQL: `SELECT * FROM user;` doesn't read the
> app's table but returns the current database login (`admin`), which looks as if all users were gone.
> Write `SELECT * FROM "user";` instead.

To run a single query without the prompt:

```bash
docker compose exec db psql -U admin umlpdb -c 'SELECT * FROM __internal_key_value__;'
```

### With a GUI tool on your machine (DBeaver, pgAdmin, IntelliJ, ...)

Connect through an SSH tunnel to the container's internal IP. On the VM, look up the IP:

```bash
cd ~/kitchencompanion
docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' $(docker compose ps -q db)
```

On **your machine**, open the tunnel and keep the terminal open while you work:

```powershell
ssh -L 5433:<container-IP>:5432 <user>@<IP>
```

Then connect the tool to host `localhost`, port `5433`, database `umlpdb`, user `admin`. The password is the
`DB_PASSWORD` in `~/kitchencompanion/.env` on the VM (`grep DB_PASSWORD ~/kitchencompanion/.env`).

The container IP can change when the containers are recreated (e.g. by `start.sh`); if the tunnel stops working,
look it up again. Don't publish port 5432 in `docker-compose.yml` instead, because that opens the database to the network.

## Backup

```bash
cd ~/kitchencompanion
docker compose exec db pg_dump -U admin umlpdb > backup_$(date +%F).sql
```

---

## Appendix: deploying a local build

Use this route only to deploy code that isn't on `dev` yet. It needs Docker Desktop on your own machine.

On your machine, from the repository root:

```powershell
# -Djib.from.image switches to the public Docker Hub base image: the default base image in build.gradle
# is in the private git.nrw registry and needs a login (otherwise jib hangs with "The base image requires auth").
gradle :examples:kitchencompanion:backend:jibDockerBuild -Djib.to.image=kitchencompanion/backend -Djib.from.image=eclipse-temurin:21-jre
gradle :examples:kitchencompanion:frontend:buildImageLocal      # produces image "kitchencompanion/frontend"

docker images | findstr kitchencompanion                        # check the image names
docker save kitchencompanion/backend kitchencompanion/frontend -o kc-images.tar
scp kc-images.tar <user>@<IP>:~/
```

On the VM:

```bash
docker load -i ~/kc-images.tar
```

Then change the two `image:` lines in `~/kitchencompanion/docker-compose.yml` to `kitchencompanion/backend` and
`kitchencompanion/frontend`, and run the three compose commands from step 6 by hand in `~/kitchencompanion`
(not `start.sh`, which would try to pull the registry images).
