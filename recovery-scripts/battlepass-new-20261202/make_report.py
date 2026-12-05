from pathlib import Path
import json,yaml,zipfile,hashlib
R=Path('G:/CodexWork/battlepass-new-20261202');A=R/'after';M=json.loads((R/'install-manifest.json').read_text());out=Path('G:/BMS-Claude/handoff/CODEX-BATTLE-PASS-IMPLEMENTED-20261202.md')
sources=yaml.safe_load((A/'plugins/AnotherLevelBattlePass/expsources.yml').read_text())
config=yaml.safe_load((A/'plugins/BMSBattlePass/config.yml').read_text())
milestones='\n'.join(f'- Level {l}: {sum(100+40*(x-1) for x in range(1,l)):,} cumulative XP'+(f'; next level costs {100+40*(l-1):,} XP.' if l<100 else '; maximum level.') for l in [1,10,25,50,75,90,99,100])
rates='\n'.join(f'- {r:,} activity XP/hour + 24 playtime XP/hour: {(r+24)*3:,} XP/day; {203940/((r+24)*3):.1f} days.' for r in [1500,1800,2200])
ore='\n'.join(f'- `{k}`: {v} XP per successfully mined block.' for k,v in config['mining']['vanilla'].items() if not k.startswith('DEEPSLATE_'))
mobs='\n'.join(f'- {k}: {v} XP.' for k,v in sources['sources']['mob-kill']['entities'].items())
text=f'''# BMS New Battle Pass — implementation and Claude website handoff

2 December 2026, Asia/Dhaka. Applies to **BMS New**, not BMS_CURRENT.
Supersedes the XP-curve and pricing-formula assumptions in CODEX-PROMPT-BATTLE-PASS.md. User approved the 203,940 XP proposal and asked for activity-based progression with 2 XP per five minutes. Rewards and the 100-level maximum are unchanged.

## Progression for the website calculator

- Start: level 1, 0 XP. Maximum: level 100.
- XP to advance from current level L, for L=1..99: **100 + 40 × (L − 1)**.
- Cumulative XP to reach level L: **100 × (L − 1) + 20 × (L − 1) × (L − 2)**.
- Total level 1 → 100: **203,940 XP**, verified by summing all 99 transitions.
- Old total: 495,000 XP. Reduction: 58.8%.
- The table has a level-100 storage cap of 4,060 XP; that is not an extra level cost. No level 101 exists.
- Existing levels are retained. Banked within-level XP exceeding a new threshold carries into further levels on login/activity/purchase; no reset or proportional reduction of earned progress was performed.

{milestones}

## Completion-time model

Assumes three active hours each day, starting level 1, no paid XP/levels, no Ultimate, no missed days. These are planning rates, not measured live hourly earning rates.

{rates}

The 30–45-day range needs roughly **1,487–2,242 activity XP/hour**, plus 24 playtime XP/hour. Player outcomes vary with activity and efficiency. Do not promise that every player will reach level 100 in exactly 30–45 days.

Playtime: **2 XP every 300 seconds**, with the existing movement requirement. Three hours gives 72 playtime XP/day. It is a small bonus, not the main progression route; do not describe movement detection as complete protection against all AFK methods.

## Mining XP

Survival/adventure only. Vanilla ores must produce valid tool drops. One reward per mined block, not per Fortune drop. Player-placed supported ores are tracked in persistent chunk metadata, so re-placing ores does not create an XP loop. Piston-moved ore destinations are marked as placed. Ores placed before this tracking was installed cannot be identified retroactively.

{ore}

Deepslate variants give the same XP as their regular variants.

- Mythril: **100 XP** (`bms_minerals:mythril_ore` and its configured deepslate alias).
- Argent: **150 XP** (`bms_minerals:silver_ore` / `silver_ore_deepslate`; silver is the internal Argent ID).
- Malachite: **200 XP** (`bms_minerals:malachite_ore` / `malachite_ore_deepslate`).
- Netherite-related mining means **Ancient Debris**; smelting or repeatedly crafting netherite grants no separate crafting XP.
- There is no XP for ordinary stone/dirt, block placement, PvP, or arbitrary crafting.
- Natural ore generation settings and Forge recipes were not changed.

## Combat XP

Uses native AnotherLevelBattlePass mob-kill handling. Player must be credited as killer. Its existing spawner-mob exclusion remains enabled. Unlisted mobs give zero XP. Mythic bosses with these entity types currently receive their entity-type reward; no separate boss-completion XP integration was added.

{mobs}

## Fishing and farming XP

- Successful fishing catch: **25 XP**, once per catch/hook, not per item quantity. Failed minigames, failed casts, caught entities and cancelled catches give no reward.
- Supports the installed BMSFishingMinigame approved native catch and CustomFishing SUCCESS event. Duplicate native/custom notifications for a hook are deduplicated.
- Mature vanilla wheat, carrots, potatoes, beetroot and nether wart: **4 XP per manually broken crop**.
- Mature CustomCrops crop: **12 XP per manual break/harvest**, including mature premium variants. Immature crops and non-player harvests give none.
- Farming-only limit: **40 XP per player per clock minute**, shared by vanilla and custom crops; this prevents bulk harvests from instantly finishing the pass. It does not limit mining, fishing or combat. The minute counter resets on reconnect; it is not a persistent rolling-hour limit.
- Crop growth, fertilizer, crop drops and fishing loot remain unchanged.

## Game shop prices and purchases

- Premium: **600 Shards = 300 taka**.
- Ultimate: **2,000 Shards = 1,000 taka**. Premium + up to 30 levels from current normalized level, capped at 100. Already-Premium players can buy it. One claim per configured season. At level 100 it gives no extra levels.
- Instant next level: **4 × current level Shards**, retained from the agreed pricing. Level 1 costs 4; level 10 costs 40; level 50 costs 200; level 99 costs 396.
- Level 1 → 100 through individual paid upgrades: **19,800 Shards = 9,900 taka**.
- **Do not use required_exp / 25 for the new curve.** It no longer equals 4 × level. Use current level × 4. The game lore, balance requirement and debit use that same rule.
- Premium price is updated in all four shop locations: displayed price, required balance, deny message and actual debit (now enforced by the bridge). The info book's level price is updated too.
- Ultimate button: slot 21, nether star. Premium slot 20, rewards shortcut 22, level upgrade 24, info 31. All 54 occupied menu slots are unique.
- Purchases use `bmsbp buy <online-player> premium|ultimate|level`; the bridge rechecks balance, ownership and level before debit. Native PixelProfiler Shards wallet is used. These are staff/console commands; players access them through the shop.

### Important website price consequence

The originally requested XP products remain **100 XP / 2 taka**, **1,000 XP / 20 taka**, **10,000 XP / 200 taka**; no website prices were changed here. With the reduced XP curve and retained 4 × level skip pricing, XP packs can be cheaper than buying equivalent late-game levels. These are now differently priced products; do not claim price equivalence in the website guide. If equal pricing is wanted, the XP-product prices or skip formula need a separate decision.

## Exact website console commands

Run on the BMS New backend console, with actual player names. No leading slash required. Backend console commands do not use `%player_name%` placeholders.

```text
lp user {{player}} permission set al.battlepass.premium true
bmsbp ultimate {{player}}
bpa addexp {{player}} 100
bpa addexp {{player}} 1000
bpa addexp {{player}} 10000
```

Premium command grants access only. Ultimate console command grants Premium, levels and the season marker **without charging in-game Shards**: the website already collected payment. Do not use `bmsbp buy` for website delivery, and do not run both an XP bonus and Ultimate for the same Ultimate purchase.

- **Premium offline:** LuckPerms can save the permission for an offline known user. Use the server's exact name/UUID resolution.
- **Ultimate offline:** durably queues in `plugins/BMSBattlePass/deliveries.yml`, delivered about two seconds after the matching player logs in and their profile is ready. Console says QUEUED with order ID. Name is case-insensitive for matching; a misspelled name remains queued for that name. Repeating Ultimate in the same season is rejected rather than granting twice.
- **Native `bpa addexp` offline:** rejects with `No player was found`. The website must queue XP-product commands until the player is online; an accepted panel HTTP request alone is not proof that this command delivered XP.
- Native XP commands carry across multiple levels and retain remainder; they stop at level 100.
- Native `bpa addexp` has no order-ID deduplication. The website must record fulfilled order IDs and avoid replaying already delivered XP purchases. Premium permission is naturally repeatable; Ultimate has backend season deduplication.

## Permissions, season control and maintenance

- Premium: `al.battlepass.premium` (native).
- Ultimate owned marker: `bms.battlepass.ultimate` (default false).
- Staff bridge permission: `bms.battlepass.admin` (default op). Do not grant to ordinary players.
- Current bridge season ID: **season-2026-12**. It is an explicit identifier, not an automatic monthly expiry.
- On the next Battle Pass season, coordinate native pass/reset settings first, then change `season-id` in BMSBattlePass/config.yml and run `bmsbp reload`. Old Ultimate history remains in the ledger; the new ID allows one new Ultimate. Online players' marker is refreshed on reload, offline players' marker is refreshed when they join. Do not change season ID mid-season.
- Premium is a normal LuckPerms permission with no automatic expiration. A season reset must explicitly handle Premium if it should expire; this task did not revoke current players' Premium access.
- Pending paid/queued orders from another season are not automatically applied to the new season; staff must resolve them before switching.
- `bmsbp status {{player}}`: current saved level/XP, season, Ultimate order ID and pending state.
- `bmsbp reload`: reload bridge config and refresh online Ultimate markers. For native XP table/sources, use native `bpa reload` or restart; plugin JAR updates require backend restart.
- `bmsbp selftest`: console-only isolated test profile, native DB progression, permissions/Ultimate, cap/retry and tracking checks. It never changes a real player's wallet or claims rewards.
- Paid delivery journal is durable. A PAID/DELIVERING transaction resumes on login toward its saved XP target without charging again. A crash during the payment/save boundary can leave PAYING; it is deliberately blocked for staff review, not automatically charged again. There is no universal distributed transaction between the wallet, native pass and permission databases.

## Verification

Final deployed bridge version: **1.0.1**. Backend is running. All **17 isolated backend checks passed** after the fishing adapter correction. Native progression results from level 1 / 0 XP: +100 → level 2 / 0 XP; +1,000 → level 6 / 100 XP; +10,000 → level 21 / 400 XP; +20,400 → level 31 / 0 XP. A very large grant caps at level 100. Ultimate from level 90 / 123 XP reaches level 100 / 123 XP. Premium and Ultimate marker were saved; retry did not add XP again.

An existing level-1 profile with 123 saved XP first normalizes to level 2 / 23 XP under the new curve, then Ultimate reaches level 32 / 23 XP. This is why the test log for that special case shows 32 rather than 31; the clean level-1 / 0-XP case reaches 31.

See `BMS-BATTLE-PASS-TEST-RESULTS.txt` in the supplied configuration ZIP for exact live logs and limits of testing. Native API tests use an isolated `BMSBP_Test` profile with a temporary LuckPerms UUID; its nodes are restored and test Battle Pass rows/orders are deleted afterward. The native online-only command rejection was tested separately for 100, 1,000 and 10,000 XP. Offline Shards purchasing was correctly rejected with no debit.

No real-player paid purchase was used for testing. No client was logged into a separate test Minecraft account, so actual GUI clicking and a real player's mining/fishing/crop session are not claimed as tested. The plugin compiled against the installed APIs and loaded successfully on the live backend; event wiring was checked against the actual installed minigame and crop configurations.

## Changed files, source and backups

Changed existing files:
{chr(10).join('- `/'+f+'`' for f in M['changed'])}

Added `plugins/BMSBattlePass.jar`, `plugins/BMSBattlePass/config.yml`, runtime `plugins/BMSBattlePass/deliveries.yml`, and ore-placement metadata in chunks when supported ores are placed/mined. Native Battle Pass plugin JAR was not changed.

- PC backup: `{M['backup_pc']}`.
- Backend backup: `{M['backup_server']}`.
- First bridge build also preserved at `/BMS_Backups/BMSBattlePass-1.0.0-before-fishing-fix.jar` before installing the fishing adapter correction.
- Source/build files: `G:/CodexWork/battlepass-new-20261202/`.
- Local workspace maintenance: C: was full while updating the existing analysis view. The previous generated intermediate `C:/Users/Kaiser-Fahim/Documents/Codex/2026-11-06/can-you-access-this-api-key-4/work/after-rpg-generated.zip` was preserved byte-for-byte (SHA-256 verified) at `G:/CodexWork/battlepass-new-20261202/preserved-local-intermediates/after-rpg-generated.zip`, freeing about 22 MB. No server pack was changed by this move.
- Config bundle: `G:/BMS-Claude/handoff/BMS-BATTLE-PASS-UPDATED-CONFIGS-20261202.zip`.
- Rewards files and active pass file are hash-checked against the original snapshots. BMS_CURRENT and proxy/resource-pack files were not modified.

Rollback: restore the three original YAML files, disable/remove BMSBattlePass.jar and restart BMS New. The backup database is point-in-time and is not required for a config rollback: restoring it would undo later player progress. Player-placed ore metadata can remain inert if the bridge is disabled.

## Suggested public guide text

Reach Battle Pass level 100 by playing actively: mine ores, defeat hostile mobs, complete successful fishing catches and harvest mature crops. Each next level costs 40 more XP, beginning at 100 XP for level 2. The full journey from level 1 to level 100 requires 203,940 XP. Playtime adds only 2 XP per five minutes while moving. With roughly three active hours each day, the balance targets about 30–45 days; your activities and efficiency affect your progress.

Premium costs 600 Shards and unlocks the premium reward track. Ultimate costs 2,000 Shards and includes Premium plus up to 30 levels from your current level, capped at level 100. Ultimate can be claimed once per season. Already-Premium players can still purchase Ultimate. Individual next-level upgrades cost four times your current level in Shards.
'''
menuPath=A/'plugins/PixelProfiler/shops/market/premiums/battlepass.yml'
menuLines=menuPath.read_text(encoding='utf-8').splitlines()
locations=[('Premium displayed price','✦600 Shards'),('Premium required balance',"output: '600'"),('Premium deny text','need ✦600 Shards'),('Premium debit/delivery command','bmsbp buy %player_name% premium'),('Instant level displayed price','Upgrade Cost'),('Instant level required balance',"output: '%math_0:1_{albattlepass_level}*4%'"),('Instant level deny text','need ✦%math_0:1_{albattlepass_level}*4%'),('Instant level debit/delivery command','bmsbp buy %player_name% level'),('Info book next-level cost','Next Tier Cost'),('Ultimate button','ultimate_pass:'),('Ultimate displayed price','✦2000 Shards'),('Ultimate required balance',"output: '2000'"),('Ultimate deny text','need ✦2000 Shards'),('Ultimate debit/delivery command','bmsbp buy %player_name% ultimate')]
text+='\n## Shop change line references\n\nAll references below are in `/plugins/PixelProfiler/shops/market/premiums/battlepass.yml` (new deployed file). Actual debit is checked in the bridge, not a separate unguarded currency command.\n\n'
for label,needle in locations:
 matches=[i for i,line in enumerate(menuLines,1) if needle in line]
 assert matches,(label,needle)
 text+=f'- {label}: line {matches[0]}.\n'
out.write_text(text,encoding='utf-8')
bundle=out.parent/'BMS-BATTLE-PASS-UPDATED-CONFIGS-20261202.zip'
with zipfile.ZipFile(bundle,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as z:
 for p in A.rglob('*'):
  if p.is_file():z.write(p,p.relative_to(A).as_posix())
 z.write(out,out.name);z.write(R/'src/BMSBattlePass.java','source/BMSBattlePass.java');z.write(R/'install-manifest.json','install-manifest.json')
 test=R/'BMS-BATTLE-PASS-TEST-RESULTS.txt'
 if test.exists():z.write(test,test.name)
print('Wrote',out,'and',bundle)
