"""Export piston2 geometry and a tiled inventory model using PortalMod's beam sprite."""
import json

BEAM = 'portalmod:block/platform_beam'


def slices(length, start, end, first, last, anchor_end=False):
    """Fixed-size endcaps and clipped repeats, all measured in model pixels."""
    sign = 1 if end > start else -1
    period = abs(end - start) - first - last
    leading = min(first, length / 2 if length < first + last else first)
    trailing = min(last, length - leading)
    result = []
    if leading:
        result.append((0, leading, start, start + sign * leading))
    cursor, stop = leading, length - trailing
    while stop - cursor > 1e-8:
        if period <= 0:
            raise ValueError('No repeatable pixels between fixed borders')
        remaining = stop - cursor
        offset = (period - remaining % period) % period if anchor_end else 0
        if offset < 1e-8 or period - offset < 1e-8:
            offset = 0
        count = min(remaining, period - offset)
        uv = start + sign * (first + offset)
        result.append((cursor, cursor + count, uv, uv + sign * count))
        cursor += count
    if trailing:
        result.append((stop, length, end - sign * trailing, end))
    return result


def face_axes(side):
    return {'north': (0, -1, 1, -1, 2, -1), 'south': (0, 1, 1, -1, 2, 1),
            'east': (2, -1, 1, -1, 0, 1), 'west': (2, 1, 1, -1, 0, -1),
            'up': (0, 1, 2, 1, 1, 1), 'down': (0, 1, 2, -1, 1, -1)}[side]


def package_piston(jar, directory):
    project = json.loads((directory / 'project file/piston2.bbmodel').read_text(encoding='utf-8'))
    parts = {}
    for part in project['elements']:
        if part['type'] != 'cube' or any(part.get('rotation', [0, 0, 0])):
            raise ValueError('Piston parts must be unrotated cubes')
        name = part['name']
        bounds = {bound: [part[bound][axis] - part['origin'][axis] for axis in range(3)]
                  for bound in ('from', 'to')}
        faces = {}
        for side, source in part['faces'].items():
            if source.get('rotation', 0):
                raise ValueError('Piston face UV rotations need an explicit mapping')
            if side in ('up', 'down'):
                v = 0 if side == 'up' else 6
                uv, borders = [6, v, 12, v + 6], [2, 2, 2, 2]
            elif name.startswith('r'):
                uv = source['uv']
                rim = min(2, (abs(uv[2] - uv[0]) - 2) / 2)
                borders = [rim, rim, 8, 2]
            else:
                uv, borders = [0, source['uv'][1], 6, source['uv'][3]], [2, 2, 0, 0]
            faces[side] = {'uv': uv, 'borders': borders, 'anchorVEnd': name.startswith('r') and side not in ('up', 'down')}
        parts[name] = {**bounds, 'faces': faces}
    if set(parts) != {'foot', 'head', 'r1', 'r2'}:
        raise ValueError('piston2 must contain foot, head, r1 and r2')
    jar.writestr('assets/sableprops/piston_parts.json', json.dumps({'texture': BEAM, 'parts': parts}))
    elements = []
    for name, offset, axial in [('foot', (8, 1, 8), 1), ('r1', (8, 1, 8), .4),
                                ('r2', (8, 6, 8), .4), ('head', (8, 11, 8), 1)]:
        part = parts[name]
        low = [part['from'][a] * (axial if a == 1 else 1) + offset[a] for a in range(3)]
        high = [part['to'][a] * (axial if a == 1 else 1) + offset[a] for a in range(3)]
        for side, face in part['faces'].items():
            ua, us, va, vs, depth, ds = face_axes(side)
            uv, b = face['uv'], face['borders']
            for u in slices(high[ua] - low[ua], uv[0], uv[2], b[0], b[1]):
                for v in slices(high[va] - low[va], uv[1], uv[3], b[2], b[3], face['anchorVEnd']):
                    a, z = low.copy(), high.copy()
                    a[depth] = z[depth] = high[depth] if ds > 0 else low[depth]
                    for axis, sign, span in [(ua, us, u), (va, vs, v)]:
                        a[axis], z[axis] = ((low[axis] + span[0], low[axis] + span[1]) if sign > 0
                                             else (high[axis] - span[1], high[axis] - span[0]))
                    elements.append({'from': a, 'to': z, 'faces': {side: {'texture': '#beam', 'uv': [u[2], v[2], u[3], v[3]]}}})
    model = {'parent': 'minecraft:block/block', 'textures': {'beam': BEAM, 'particle': '#beam'}, 'elements': elements}
    jar.writestr('assets/sableprops/models/item/hydraulic_piston.json', json.dumps(model, separators=(',', ':')))
