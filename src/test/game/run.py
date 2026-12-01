"""Run a hidden real Minecraft client; no desktop input, isolated disposable saves."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile
import msvcrt

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT))
from build import ARTIFACT, FORGE, library, runtime_libraries, portalmod_jar
if '--artifact' in sys.argv:
    ARTIFACT = Path(sys.argv[sys.argv.index('--artifact') + 1]).resolve()

launcher = Path(os.environ['APPDATA']) / '.sklauncher'
instance = launcher / 'instances/portal'
run = ROOT / 'build/sculpture-game'
run.mkdir(parents=True, exist_ok=True)
lock = (run / 'run.lock').open('a+b')
lock.seek(0)
if lock.read(1) == b'':
    lock.write(b'0')
    lock.flush()
lock.seek(0)
try:
    msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
except OSError:
    raise RuntimeError('An isolated game probe is already running') from None
config = run / 'config'
config.mkdir(exist_ok=True)
(config / 'sableprops-common.toml').write_text('physicsProps = ' + str('--physics-off' not in sys.argv).lower() + '\n', encoding='utf-8')
(config / 'sableprops-client.toml').write_text('optimizedPortals = true\n', encoding='utf-8')
classes = run / 'probe-classes'
classes.mkdir(exist_ok=True)
for old in classes.rglob('*.class'):
    old.unlink()
installed_addons = {p.name.lower(): p for p in (instance / 'mods').glob('*.jar') if p.name.lower().startswith(('glacier-', 'apertureprops-'))}
deps = [p for p in (ROOT / 'build/compile-libs').glob('*.jar')
        if (not p.name.startswith('portalmod-1.') or p.name == portalmod_jar(instance).name)
        and not p.name.lower().startswith(('glacier-', 'apertureprops-'))]
deps.extend(installed_addons.values())
forge_boot = ROOT / 'build/verify/game/runtime' / library(launcher, f'net.minecraftforge:forge:{FORGE}').relative_to(launcher)
classpath = os.pathsep.join(map(str, [ARTIFACT, forge_boot, *deps]))
subprocess.run(['javac', '--release', '8', '-proc:none', '-cp', classpath, '-d', str(classes),
                *map(str, (ROOT / 'src/test/game').rglob('*.java'))], check=True)
mods = run / 'mods'
mods.mkdir(exist_ok=True)
# This directory belongs exclusively to this runner, never to the user's instance.
for old in mods.glob('*.jar'):
    old.unlink()
for source in (instance / 'mods').glob('*.jar'):
    name = source.name.lower()
    if (name.startswith('portalmod-1.') or '--base-only' not in sys.argv and name.startswith('geckolib-')
        or '--beams' in sys.argv and name.startswith('portalmod-mod-')
        or '--beams' not in sys.argv and '--base-only' not in sys.argv and name.startswith(('portalmod-mod-', 'apertureprops-'))
        or '--migration' in sys.argv and '--compat' in sys.argv and name.startswith('customizable portalgun skins')
        or '--orbit' in sys.argv and name.startswith('glacier-')
        or '--glacier' in sys.argv and name.startswith('glacier-')
        or '--pehkui' in sys.argv and name.startswith(('glacier-', 'pehkui-'))
        or '--compat' in sys.argv and name.startswith(('glacier-', 'portalmodadditions-', 'pehkui-', 'moregels-'))):
        shutil.copyfile(source, mods / source.name)
if '--without-sable' not in sys.argv:
    shutil.copyfile(ARTIFACT, mods / ARTIFACT.name)
with zipfile.ZipFile(mods / 'sculpture-game-probe.jar', 'w') as jar:
    jar.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\r\nMixinConfigs: sculpture-game.mixins.json\r\n\r\n')
    jar.writestr('META-INF/mods.toml', 'modLoader="javafml"\nloaderVersion="[36,37)"\nlicense="Private test"\n[[mods]]\nmodId="sculpturegametest"\nversion="1"\ndisplayName="Sculpture Background Probe"\n')
    jar.writestr('sculpture-game.mixins.json', json.dumps(dict(required=True, minVersion='0.8',
        package='dev.sableprops.gametest.mixin', compatibilityLevel='JAVA_8', client=['BackgroundWindowMixin', 'BackgroundMouseMixin'] + (['GelPacketSpyMixin'] if '--migration' in sys.argv else []),
        mixins=['OrbitPoseThrowMixin'] if '--orbit' in sys.argv else [],
        injectors=dict(defaultRequire=1))))
    for source in classes.rglob('*.class'):
        if '--orbit' in sys.argv:
            if source.name not in ('OrbitOnlyGameMod.class', 'OrbitPoseGameProbe.class') and 'gametest' not in source.parts:
                continue
        elif source.name == 'OrbitOnlyGameMod.class':
            continue
        jar.write(source, source.relative_to(classes).as_posix())
options = 'renderDistance:2\nmaxFps:20\nmipmapLevels:0\nfullscreen:false\npauseOnLostFocus:false\nsoundCategory_master:0.0\n'
if '--piston-pack' in sys.argv:
    import struct
    import zlib
    pack = run / 'resourcepacks/piston-probe'
    texture = pack / 'assets/portalmod/textures/block/platform_beam.png'
    texture.parent.mkdir(parents=True, exist_ok=True)
    (pack / 'pack.mcmeta').write_text(json.dumps({'pack': {'pack_format': 6, 'description': 'Piston UV regression fixture'}}))
    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
    rows = b''.join(b'\0' + bytes(value for x in range(32) for value in (20 + x // 2 * 13, 20 + (y % 32) // 2 * 13, 50 + (x // 2 + y // 2) % 2 * 100 + y // 32 * 30, 255)) for y in range(64))
    texture.write_bytes(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 32, 64, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(rows)) + chunk(b'IEND', b''))
    texture.with_suffix('.png.mcmeta').write_text(json.dumps({'animation': {'frametime': 2}}))
    options += 'resourcePacks:["vanilla","file/piston-probe"]\n'
(run / 'options.txt').write_text(options, encoding='utf-8')
mc = '1.16.5-forge-36.2.34'
libraries = [library(launcher, f'net.minecraftforge:forge:{FORGE}'), *runtime_libraries(launcher), launcher / 'versions' / mc / (mc + '.jar')]
# Keep Forge's transformed dependency cache inside the workspace.
local = ROOT / 'build/verify/game/runtime'
libraries = [local / source.relative_to(launcher) for source in libraries]
missing = [source for source in libraries if not source.is_file()]
if missing:
    raise FileNotFoundError(missing)
java = launcher / 'runtime/jre-legacy/windows-x64/jre-legacy/bin/java.exe'
native = ROOT / 'build/verify/game/natives'
cache = run / 'java-cache'
cache.mkdir(exist_ok=True)
heap = sys.argv[sys.argv.index('--heap') + 1] if '--heap' in sys.argv else ('3G' if '--compat' in sys.argv else '2G')
cmd = [str(java), '-Xmx' + heap, '-XX:ActiveProcessorCount=2', '-Dfml.earlyprogresswindow=false',
       '-Dsableprops.gameSuite=' + ('contacts' if '--contacts' in sys.argv else 'editor' if '--editor' in sys.argv else 'glacier' if '--glacier' in sys.argv else 'migration' if '--migration' in sys.argv else 'beams' if '--beams' in sys.argv else 'portalwork' if '--portal-work' in sys.argv else 'pehkui' if '--pehkui' in sys.argv else 'settings' if '--settings' in sys.argv else 'orbit' if '--orbit' in sys.argv else 'piston' if '--piston' in sys.argv else 'objects' if '--objects' in sys.argv else 'compat' if '--compat' in sys.argv else 'sculpture'),
       '-Dsableprops.editorUiOnly=' + str('--editor-ui-only' in sys.argv).lower(),
       '-Dsableprops.expectedPhysics=' + str('--physics-off' not in sys.argv).lower(),
       '-Dsableprops.strictCore=' + str('--settings' in sys.argv and '--base-only' in sys.argv).lower(),
       '-Dsableprops.withCompat=' + str('--compat' in sys.argv).lower(),
       '-Dsableprops.pistonPack=' + str('--piston-pack' in sys.argv).lower(),
       '-Dmixin.debug.export=' + str('--orbit' in sys.argv or '--pehkui' in sys.argv).lower(),
       '-Dmixin.debug.export.filter=' + ('net.minecraft.client.renderer.entity.EntityRendererManager' if '--pehkui' in sys.argv else 'net.minecraft.entity.Entity'),
       '-Djava.library.path=' + str(native), '-Dorg.lwjgl.librarypath=' + str(native),
       '-Dorg.bytedeco.javacpp.cachedir=' + str(cache), '-Djava.io.tmpdir=' + str(cache),
       '-cp', os.pathsep.join(map(str, libraries)), 'cpw.mods.modlauncher.Launcher',
       '--launchTarget', 'fmlclient', '--fml.forgeVersion', '36.2.34', '--fml.mcVersion', '1.16.5',
       '--fml.forgeGroup', 'net.minecraftforge', '--fml.mcpVersion', '20210115.111550',
       '--gameDir', str(run), '--assetsDir', str(launcher / 'assets'), '--assetIndex', '1.16',
       '--version', mc, '--username', 'SculptureTest', '--uuid', '00000000000000000000000000000042',
       '--accessToken', '0', '--userType', 'legacy', '--versionType', 'release', '--width', '320', '--height', '240']
with (run / 'console.log').open('w', encoding='utf-8') as log:
    child = subprocess.Popen(cmd, cwd=run, stdout=log, stderr=subprocess.STDOUT,
                             creationflags=subprocess.CREATE_NO_WINDOW)
    (run / 'process-id.txt').write_text(str(child.pid))
    try:
        result = child.wait(timeout=420)
    except subprocess.TimeoutExpired:
        child.kill()
        child.wait()
        raise RuntimeError('Minecraft probe exceeded its startup/test deadline; see console.log') from None
print('Game probe exit:', result)
passed = 'SCULPTURE_GAME_PASS' in (run / 'console.log').read_text(encoding='utf-8', errors='replace')
sys.exit(result if result else 0 if passed else 1)
