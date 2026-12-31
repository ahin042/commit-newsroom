# Commit Newsroom

English | [한국어](README.ko.md)

Put off committing, and your status bar goes to breaking news.

![News ticker in the status bar](docs/ticker-en.gif)

Commit Newsroom is a plugin for IntelliJ-based IDEs that reports your commit status as a news ticker in the status bar. Its headlines cover how many lines you haven't committed, how long they've been sitting there, and how many commits you haven't pushed.

- Works in IntelliJ-based IDEs 2025.3 and later, with the Git plugin enabled.
- Only reads your files and Git state. It never changes them.
- Speaks English and Korean.

## Alert levels

Reaching either the line count or the time limit raises the level. The higher the level, the more urgent the news.

| Level | Lines | Time | Sample headline |
|---|---|---|---|
| Calm | | | `[Brief]` Commit officials: "Nothing unusual to report" |
| Caution | 100 | 1 hour | `[Breaking]` 120 uncommitted lines reported, officials say "still fine" |
| Warning | 300 | 3 hours | `[Weather]` Storm clouds of 340 uncommitted lines moving in, bring a commit umbrella |
| Disaster | 500 | 6 hours | `[Emergency Alert]` 620 uncommitted lines approaching, commit immediately |

- The line count is lines added plus lines deleted. New files count, binary files don't.
- For new files Git doesn't track yet, only the first 1,000 in each repository and the first 1 MB of each file are counted.
- Time runs from your first uncommitted change. It carries over IDE restarts and resets once no changes are left.
- A level change, a commit or a push cuts in right away as breaking news.
- With several repositories, lines and commits are added up, and time follows the oldest change.

## Install

1. In your IDE, open `Settings > Plugins` and select the `Marketplace` tab.
2. Search for `Commit Newsroom` and click `Install`.

You can also install it from its [JetBrains Marketplace page](https://plugins.jetbrains.com/plugin/37763-commit-newsroom).

### Build it yourself

To try changes that aren't released yet, build the plugin from this repository. You need JDK 21.

1. Build the plugin.

   ```bash
   ./gradlew buildPlugin
   ```

2. In your IDE, open `Settings > Plugins`, click the gear icon and choose `Install Plugin from Disk...`.
3. Select the zip file in `build/distributions`.

## Use

| Action | Result |
|---|---|
| Hover | Pauses the ticker and shows the full headline |
| Click | Opens the commit window |
| Right-click | Next headline, off air for today, settings |

The ticker also pauses while you're in another app.

## Settings

Go to `Settings > Tools > Commit Newsroom`. This is also where you bring the ticker back after turning it off or taking it off air.

| Setting | Default |
|---|---|
| Show the news ticker | On |
| Off air for today | Off (once on, ends by itself the next day) |
| Headline language | Same as IDE |
| Ticker width | 360px |
| Time between headlines | 6 seconds |
| Slide headlines up when they change | On |
| Blink the label at the disaster level | On |
| Alert levels | Values in the table above |

## Language

By default, headlines are in Korean if your IDE is in Korean, and in English otherwise. Menus and settings always follow the IDE. To change the headline language, choose one under `Headline language` in the settings.

### Switch from a terminal

On macOS and Linux, you can also switch by typing one word in any terminal:

```bash
korea
```

```bash
english
```

`newsroom auto` goes back to following the IDE. The change reaches every open IDE that has the plugin within about a second.

The commands don't come with the plugin. To install them, run these once. `~/.local/bin` has to be on your `PATH`.

```bash
mkdir -p ~/.local/bin && curl -fsSL https://raw.githubusercontent.com/ahin042/commit-newsroom/main/bin/newsroom -o ~/.local/bin/newsroom && chmod +x ~/.local/bin/newsroom
```

```bash
ln -s newsroom ~/.local/bin/korea; ln -s newsroom ~/.local/bin/english
```

The commands only write one word to `~/.commit-newsroom`. The plugin reads that file and never writes to it.

## No news about pushes?

If your branch has no upstream, the plugin can't tell how many commits are unpushed, so it leaves that news out. Set the upstream once to fix it.

```bash
git push -u origin HEAD
```

## Edit the headlines

Every headline is one line in [`headlines/en.txt`](src/main/resources/headlines/en.txt) or [`headlines/ko.txt`](src/main/resources/headlines/ko.txt).

```text
[label] headline | condition, condition
[Traffic] {commits} {commits:commit/commits} waiting to be pushed, heavy congestion | commits>=3
```

`{lines}`, `{hours}` and `{commits}` are replaced with the current values, and `{commits:commit/commits}` picks the singular or plural word. The top of the file lists the conditions you can use. Rebuild the plugin to see your changes.

## Privacy

The plugin collects no data and makes no network connections. Everything it shows comes from Git on your computer.

## Development

| Command | What it does |
|---|---|
| `./gradlew runIde` | Starts an IDE with the plugin installed |
| `./gradlew build` | Builds and runs the tests |
| `./gradlew verifyPlugin` | Checks compatibility with WebStorm 2025.3.4 and IntelliJ IDEA 2026.3.2 |

The first `verifyPlugin` run downloads both IDEs, about 2.5 GB in total.

The code is in `src/main/kotlin/dev/commitnews`.

| Folder | Contents |
|---|---|
| `core` | Alert levels, headline selection and broadcast order (runs without an IDE) |
| `git` | Reads values from Git |
| `ui` | The status bar ticker |
| `settings` | Stored settings and the settings page |

To rename the plugin, change `pluginName` in `gradle.properties`. The name in `README.md` and `README.ko.md` has to be changed separately.

## License

[MIT](LICENSE)
