from pathlib import Path
import zipfile,copy,yaml,json,shutil

base=Path(__file__).resolve().parent
stage=base/'staging'
jar=Path('C:/Users/Kaiser-Fahim/Downloads/CustomFishing-2.3.28.jar')
def write(path,data):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(yaml.safe_dump(data,sort_keys=False,allow_unicode=True,width=120),encoding='utf-8')
with zipfile.ZipFile(jar) as z:
    cfg=yaml.safe_load(z.read('config.yml'))
    cfg['metrics']=False;cfg['update-checker']=False
    cfg['mechanics']['mechanic-requirements']={'game_only':{'type':'impossible'}}
    cfg['mechanics']['skip-game-requirements']={'no_skipping':{'type':'impossible'}}
    cfg['mechanics']['auto-fishing-requirements']={'no_automation':{'type':'impossible'}}
    cfg['mechanics']['global-events']={};cfg['mechanics']['global-effects']={}
    cfg['other-settings']['anti-auto-fishing-mod']=False # Pyro + Kratos own fishing validation; CF is game-only.
    write(stage/'plugins/CustomFishing/config.yml',cfg)
    commands=yaml.safe_load(z.read('commands.yml'))
    for key,value in commands.items():
        if isinstance(value,dict):value['enable']=key=='reload'
    write(stage/'plugins/CustomFishing/commands.yml',commands)
    write(stage/'plugins/CustomFishing/contents/competition/default.yml',{})
    write(stage/'plugins/CustomFishing/game-conditions.yml',{})
    defaults=yaml.safe_load(z.read('contents/minigame/default.yml'))
    games={name:copy.deepcopy(defaults[source]) for name,source in [('bms_timing','accurate_click_bar_1_easy'),('bms_hold','hold_game_easy'),('bms_tension','tension_game_easy')]}
    for game in games.values():game['time']=15;game['difficulty']='20~35'
    games['bms_timing']['title']=['<aqua>BMS • Perfect Catch']
    games['bms_hold']['tip']='<aqua>Keep the marker in the target • <yellow>Hold Sneak / release'
    games['bms_tension']['tip']='<aqua>Reel carefully • <yellow>Hold Sneak / release before the line snaps'
    games['bms_click']={'game-type':'click','difficulty':'12~18','time':8,'left-click':True,
        'title':'<aqua>BMS • Quick Reel <white>{progress}',
        'subtitle':'<yellow>Left-click {clicks} times <gray>• <white>{time_left}s'}
    games['bms_dance']={'game-type':'dance','difficulty':'20~28','time':15,'easy':False,
        'tip':'<gray>↑ Jump  ↓ Sneak  ← Left-click  → Right-click',
        'title':{f'{direction}-button{suffix}':f'<{color}>{symbol} </{color}>'
            for direction,symbol in [('left','←'),('right','→'),('up','↑'),('down','↓')]
            for suffix,color in [('', 'gray'),('-correct','green'),('-wrong','red'),('-current','gold')]},
        'display-amount':7,'subtitle':'<aqua>Follow the sequence <gray>• <white>{time_left}s',
        'sound':{'correct':'minecraft:block.amethyst_block.hit','wrong':'minecraft:block.note_block.bass'}}
    write(stage/'plugins/CustomFishing/contents/minigame/bms.yml',games)
    # Empty native examples: only the five reviewed definitions should be selectable.
    write(stage/'plugins/CustomFishing/contents/minigame/default.yml',{})
    for name in ['database.yml','translations/en.yml']:
        target=stage/'plugins/CustomFishing'/name;target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(z.read(name))
shutil.copyfile(jar,stage/'plugins/CustomFishing-2.3.28.jar')
write(stage/'plugins/BMSFishingMinigame/config.yml',yaml.safe_load((base/'config.yml').read_bytes()))
with zipfile.ZipFile(base/'official-game-resources.zip') as z:
    for name in z.namelist():
        if not name.startswith('assets/customfishing/') or name.endswith('/'):continue
        target=stage/'plugins/ItemsAdder/contents/bms_customfishing_games/resourcepack'/name
        target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(z.read(name))
write(stage/'plugins/ItemsAdder/contents/bms_customfishing_games/configs/info.yml',{'info':{'namespace':'bms_customfishing_games'}})
(base/'native-plan.json').write_text(json.dumps({'engine':'PyroFishingPro','games':list(games),'automaticFishing':False,
    'nativeCustomFishingLoot':False,'CFMarketAndBagCommands':False,'gameSkip':False,'requiresResourcePackMerge':True,'liveDeployed':False},indent=2))
print('Prepared five native game configurations, isolated CustomFishing settings and namespaced game graphics.')
