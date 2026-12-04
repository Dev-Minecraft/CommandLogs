# CommandLogs

Paper command-audit plugin for player, staff and console commands.

## Features
- Records player and console commands in daily files under `plugins/CommandLogs/logs/`.
- Labels players as OWNER, ADMIN, STAFF or PLAYER using configurable permission nodes.
- Search recent entries with `/commandlogs lookup [keyword] [lines]`.
- Reload settings with `/commandlogs reload`.
- Redacts authentication commands by default, including common AuthMe login/register labels.
- Excludes its own management commands from the audit file.

## Requirements
- Paper 1.20.6
- Java 21

## Commands
- `/commandlogs help`
- `/commandlogs lookup [keyword] [lines]` (permission: `commandlogs.view` or `commandlogs.admin`)
- `/commandlogs reload` (permission: `commandlogs.admin`)

## Role permissions
- `commandlogs.role.owner`
- `commandlogs.role.admin`
- `commandlogs.role.staff`

Assign role nodes with LuckPerms. These nodes only set the audit label.

## Build
`mvn -B clean package` produces `target/CommandLogs-1.0.0.jar`.

## Privacy
Commands listed in `logging.sensitive-command-labels` are stored with their arguments replaced by `[REDACTED]`. Add any authentication, payment or secret-bearing command labels used by your server. Restrict access to the logs folder.


## Build status
The GitHub Actions workflow builds the plugin on every push and pull request. Tag a release with `v1.0.0` to publish the compiled JAR automatically.
