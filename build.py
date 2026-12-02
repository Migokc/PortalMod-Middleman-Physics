"""Compile the Forge 1.16.5 add-on using an installed SKlauncher instance."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import urllib.request
import zipfile
from piston_assets import package_piston


ROOT = Path(__file__).resolve().parent
FORGE = '1.16.5-36.2.34'
MCP = '1.16.5-20210115.111550'
ARTIFACT = ROOT / 'build/libs/sableprops-0.15.79.jar'
PORTALMOD_VERSION = '1.3.2'
BOX3D_VERSION = 'git-3362633-1.0.4-double'
BOX3D_HASH = 'bab4299ec1ef345c7bac88854159233b92b8d20c12df2defaefe70b5e985d22b'
BOX3D_REPOSITORY = 'https://repo-api.modlabs.cc/repo/maven/maven-public/cc/modlabs/box3d4j'


def library(launcher, name):
    group, artifact, version, *classifier = name.split(':')
    filename = '-'.join((artifact, version, *classifier)) + '.jar'
    return launcher / 'libraries' / group.replace('.', '/') / artifact / version / filename


def version_metadata(launcher, name):
    path = launcher / 'versions' / name / (name + '.json')
    return json.loads(path.read_text(encoding='utf-8'))


def runtime_libraries(launcher):
    profile = version_metadata(launcher, '1.16.5-forge-36.2.34')
    vanilla = version_metadata(launcher, '1.16.5')
    selected = {}
    for spec in profile['libraries'] + vanilla['libraries']:
        parts = spec['name'].split(':')
        if parts[0:2] == ['net.minecraftforge', 'forge'] or len(parts) != 3:
            continue
        if parts[0:2] == ['com.google.guava', 'guava'] and parts[2] != '25.1-jre':
            continue
        if 'rules' in spec and not any(
            rule['action'] == 'allow' and rule.get('os', {}).get('name', 'windows') == 'windows'
            for rule in spec['rules']
        ):
            continue
        path = library(launcher, spec['name'])
        if path.is_file():
            selected.setdefault(tuple(parts[:2]), path)
    return list(selected.values())


def box3d_runtime():
    path = ROOT / 'build/box3d-upstream' / f'box3d4j-{BOX3D_VERSION}.jar'
    if not path.is_file():
        path.parent.mkdir(parents=True, exist_ok=True)
        with urllib.request.urlopen(f'{BOX3D_REPOSITORY}/{BOX3D_VERSION}/{path.name}', timeout=60) as response:
            contents = response.read(16 * 1024 * 1024)
        if hashlib.sha256(contents).hexdigest() != BOX3D_HASH:
            raise ValueError('Downloaded Box3D4j checksum mismatch')
        pending = path.with_suffix('.tmp')
        pending.write_bytes(contents)
        pending.replace(path)
    if hashlib.sha256(path.read_bytes()).hexdigest() != BOX3D_HASH:
        raise ValueError(f'Box3D4j checksum mismatch for {path}')
    return path


# Add platforms here to ship natives for them. Each extra platform costs ~2-3 MB.
NATIVE_PLATFORMS = ('windows-x86_64',)


def package_box3d(jar, binary):
    with zipfile.ZipFile(binary) as library:
        for entry in library.infolist():
            name = entry.filename
            if entry.is_dir():
                continue
            parts = name.split('/')
            if '/'.join(parts[:3]) in ('cc/modlabs/box3d', 'org/bytedeco/javacpp'):
                platform = parts[3]
                if '-' in platform and platform not in NATIVE_PLATFORMS:
                    continue
                if name.endswith(('.exp', '.lib', '.obj')):
                    continue
                leaf = name.rsplit('/', 1)[-1]
                if leaf == 'ucrtbase.dll' or leaf.startswith('api-ms-win-'):
                    # UCRT ships with Windows 10+; only the MSVC redist
                    # (msvcp140/vcruntime140/concrt140/OpenMP) needs bundling.
                    continue
                jar.writestr(name, library.read(entry))
            elif name.startswith(('META-INF/LICENSE-', 'META-INF/NOTICE-')):
                jar.writestr(name, library.read(entry))


def portalmod_jar(instance):
    expected = instance / 'mods' / f'portalmod-{PORTALMOD_VERSION}-forge-1.16.5.jar'
    if not expected.is_file():
        raise FileNotFoundError(f'PortalMod {PORTALMOD_VERSION} is required: {expected}')
    return expected


def build(launcher, instance, javac):
    box3d = box3d_runtime()
    panel_addon, = (jar for jar in (instance / 'mods').glob('*.jar')
                    if jar.name.lower().startswith('portalmod-mod-'))
    aperture, = (jar for jar in (instance / 'mods').glob('*.jar')
                 if jar.name.lower().startswith('apertureprops-'))
    dependencies = [
        library(launcher, f'net.minecraftforge:forge:{FORGE}:client'),
        library(launcher, f'net.minecraftforge:forge:{FORGE}:universal'),
        library(launcher, f'net.minecraft:client:{MCP}:srg'),
        portalmod_jar(instance),
        aperture,
        panel_addon,
        instance / 'mods/geckolib-forge-1.16.5-3.0.106.jar',
        *runtime_libraries(launcher),
    ]
    output = ROOT / 'build'
    inputs = output / 'compile-libs'
    classes = output / 'classes'
    if classes.exists():
        shutil.rmtree(classes)
    classes.mkdir(parents=True)
    inputs.mkdir(parents=True, exist_ok=True)
    # Compile/probe classpaths must never pick an old cached core before the selected jar.
    for cached in inputs.glob('portalmod-1.*.jar'):
        if cached.name != portalmod_jar(instance).name:
            cached.unlink()
    for cached in inputs.glob('apertureprops-*.jar'):
        if cached.name != aperture.name:
            cached.unlink()
    classpath = []
    for jar in dependencies:
        copy = inputs / jar.name
        shutil.copyfile(jar, copy)
        classpath.append(str(copy))
    sources = sorted((ROOT / 'src/main/java').rglob('*.java'))
    subprocess.run([
        javac, '--release', '8', '-encoding', 'UTF-8', '-proc:none', '-Xlint:all,-path,-processing,-options,-try',
        '-sourcepath', str(ROOT / 'src/main/java'), '-classpath', os.pathsep.join([str(box3d), *classpath]), '-d', str(classes),
        *map(str, sources),
    ], check=True)
    ARTIFACT.parent.mkdir(parents=True, exist_ok=True)
    temp_jar = ARTIFACT.with_suffix('.tmp')
    with zipfile.ZipFile(temp_jar, 'w', zipfile.ZIP_DEFLATED) as jar:
        jar.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\r\nMixinConfigs: sableprops.mixins.json\r\n\r\n')
        jar.write(ROOT / 'LICENSE', 'META-INF/LICENSE-sableprops.txt')
        package_box3d(jar, box3d)
        package_piston(jar, ROOT / 'hand made stuff/hydraulic piston')
        for directory in (classes, ROOT / 'src/main/resources'):
            for path in sorted(directory.rglob('*')):
                if path.is_file():
                    jar.write(path, path.relative_to(directory).as_posix())
    temp_jar.replace(ARTIFACT)
    print(ARTIFACT)
    return classpath


def test(launcher, javac, dependencies):
    output = ROOT / 'build'
    tests = output / 'test-classes'
    tests.mkdir(exist_ok=True)
    classpath = os.pathsep.join([str(ARTIFACT), *dependencies])
    sources = sorted((ROOT / 'src/test/java').rglob('*.java'))
    subprocess.run([javac, '--release', '8', '-Xlint:-options', '-proc:none', '-cp', classpath,
                    '-d', str(tests), *map(str, sources)], check=True)
    java = launcher / 'runtime/jre-legacy/windows-x64/jre-legacy/bin/java.exe'
    optional = ('apertureprops-', 'portalmod-mod-', 'geckolib-')
    base = [path for path in dependencies if not Path(path).name.lower().startswith(optional)]
    aperture = [path for path in dependencies if Path(path).name.startswith('apertureprops-')]
    panels = [path for path in dependencies if Path(path).name.lower().startswith(('portalmod-mod-', 'geckolib-'))]
    for name, jars in (('portalmod-only', [str(ARTIFACT), *base]), ('apertureprops-only', [str(ARTIFACT), *base, *aperture]),
                       ('portalmod-mod-only', [str(ARTIFACT), *base, *panels]), ('with-addons', [str(ARTIFACT), *dependencies]),
                       ('apertureprops-first', [*aperture, str(ARTIFACT), *base, *panels])):
        cache = output / 'test-native-cache' / name
        cache.mkdir(parents=True, exist_ok=True)
        print(f'Testing {name}', flush=True)
        subprocess.run([str(java), f'-Dorg.bytedeco.javacpp.cachedir={cache}', f'-Djava.io.tmpdir={cache}',
                        '-cp', os.pathsep.join([str(tests), *jars]), 'dev.sableprops.PhysicsProbe', name],
                       cwd=output, check=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--launcher', type=Path, default=Path(os.environ['APPDATA']) / '.sklauncher')
    parser.add_argument('--instance', type=Path)
    parser.add_argument('--javac', default='javac')
    parser.add_argument('--test', action='store_true', help='run the native collision regression check')
    args = parser.parse_args()
    dependencies = build(args.launcher, args.instance or args.launcher / 'instances/portal', args.javac)
    if args.test:
        test(args.launcher, args.javac, dependencies)
