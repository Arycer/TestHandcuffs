"""Convert the Blockbench models into the handcuff item and wrist assets used by the mod."""
import base64
import json
import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "src/main/resources/assets/testhandcuffs"

# Minecraft face order: top left, bottom left, bottom right, top right.
FACES = {
    "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)),
    "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),
    "east": ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)),
    "west": ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)),
    "up": ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),
    "down": ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)),
}


def read_model(name):
    return json.loads((ROOT / "blockbench" / name).read_text(encoding="utf-8"))


def write(path, data):
    destination = ASSETS / path
    destination.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(data, bytes):
        destination.write_bytes(data)
    else:
        destination.write_text(data, encoding="utf-8", newline="\n")


def keyframe_rotations(model):
    return {
        animation["name"]: {
            bone["name"]: [
                float(bone["keyframes"][0]["data_points"][0][axis])
                for axis in "xyz"
            ]
            for bone in animation["animators"].values()
        }
        for animation in model["animations"]
    }


def rotate(point, origin, degrees):
    if not any(degrees):
        return point
    x, y, z = (p - o for p, o in zip(point, origin))
    ax, ay, az = map(math.radians, degrees)
    # Blockbench animated entity groups use Three.js ZYX Euler order.
    y, z = y * math.cos(ax) - z * math.sin(ax), y * math.sin(ax) + z * math.cos(ax)
    z, x = z * math.cos(ay) - x * math.sin(ay), z * math.sin(ay) + x * math.cos(ay)
    x, y = x * math.cos(az) - y * math.sin(az), x * math.sin(az) + y * math.cos(az)
    return tuple(p + o for p, o in zip((x, y, z), origin))


def mesh_for(children, elements, rotations, transforms=()):
    for child in children:
        if isinstance(child, dict):
            rest = child.get("rotation", (0, 0, 0))
            animated = rotations.get(child["name"], (0, 0, 0))
            rotation = tuple(a + b for a, b in zip(rest, animated))
            yield from mesh_for(child["children"], elements, rotations,
                                ((child["origin"], rotation), *transforms))
            continue
        cube = elements[child]
        for face, properties in cube["faces"].items():
            if properties.get("texture") is None:
                continue
            u0, v0, u1, v1 = properties["uv"]
            uv = ((u0, v0), (u0, v1), (u1, v1), (u1, v0))
            bounds = (cube["from"], cube["to"])
            quad = []
            for corner, (u, v) in zip(FACES[face], uv):
                point = tuple(bounds[index][axis] for axis, index in enumerate(corner))
                point = rotate(point, cube["origin"], cube.get("rotation", (0, 0, 0)))
                for origin, rotation in transforms:
                    point = rotate(point, origin, rotation)
                quad.append((*point, u / 32, v / 32))
            yield quad


def normals(quad):
    a, b, c = quad[:3]
    ab = [b[i] - a[i] for i in range(3)]
    ac = [c[i] - a[i] for i in range(3)]
    cross = (ab[1] * ac[2] - ab[2] * ac[1],
             ab[2] * ac[0] - ab[0] * ac[2],
             ab[0] * ac[1] - ab[1] * ac[0])
    length = math.hypot(*cross)
    return tuple(n / length for n in cross) if length > 1e-10 else None


def write_gecko_item(model, elements):
    mesh = mesh_for(model["outliner"], elements, {})
    axes = list(zip(*(vertex[:3] for quad in mesh for vertex in quad)))
    center = [(min(axis) + max(axis)) / 2 for axis in axes]
    scale = 16 * 0.96 / max(max(axis) - min(axis) for axis in axes)

    def coordinates(point):
        return [round((p - c) * scale, 6) for p, c in zip(point, center)]

    def cube_data(cube):
        faces = {}
        for face, properties in cube["faces"].items():
            if properties.get("texture") is not None:
                u0, v0, u1, v1 = properties["uv"]
                faces[face] = {"uv": [u0, v0], "uv_size": [u1 - u0, v1 - v0]}
        return {
            "origin": coordinates(cube["from"]),
            "size": [round((end - start) * scale, 6)
                     for start, end in zip(cube["from"], cube["to"])],
            "uv": faces,
        }

    def bones_for(group, parent=None):
        bone = {"name": group["name"], "pivot": coordinates(group["origin"])}
        if parent is not None:
            bone["parent"] = parent
        if any(group.get("rotation", ())):
            bone["rotation"] = group["rotation"]
        cubes = [cube_data(elements[child]) for child in group["children"] if isinstance(child, str)]
        if cubes:
            bone["cubes"] = cubes
        yield bone
        for child in group["children"]:
            if isinstance(child, dict):
                yield from bones_for(child, group["name"])

    geometry = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry.testhandcuffs.handcuffs",
                "texture_width": model["resolution"]["width"],
                "texture_height": model["resolution"]["height"],
            },
            "bones": [bone for group in model["outliner"] for bone in bones_for(group)],
        }],
    }
    write("geo/handcuffs.geo.json", json.dumps(geometry, indent=2) + "\n")

    animation = {"format_version": "1.8.0", "animations": {}}
    write("animations/handcuffs.animation.json", json.dumps(animation, indent=2) + "\n")


def compact_ring_edge(value):
    # Keep the opening around the arm and thin only the metal outside it.
    inner_edge = 2.4
    if abs(value) <= inner_edge:
        return value
    return math.copysign(inner_edge + (abs(value) - inner_edge) * 0.65, value)


def wrist_poses(model):
    poses = keyframe_rotations(model)
    # Mirror the arms and reduce inward tilt so the wrists stay side by side.
    for pose, roll in (("handcuffsfront", 14), ("handcuffs", 16)):
        arms = poses[pose]
        pitch = sum(arms[arm][0] for arm in ("right_arm", "left_arm")) / 2
        arms["right_arm"] = [pitch, 0, -roll]
        arms["left_arm"] = [pitch, 0, roll]
    return poses


def wrist_mesh(ring, elements, center):
    # Reorient the closed rings around the long axis of a vanilla player arm.
    quads = mesh_for(ring["children"], elements, {})
    result = []
    for quad in quads:
        points = [[compact_ring_edge((x - center[0]) * 1.07) / 16,
                   ((z - center[2]) * 0.8 + 9.25) / 16,
                   compact_ring_edge(-(y - center[1]) * 1.07) / 16, u, v] for x, y, z, u, v in quad]
        normal = normals(points)
        if normal is not None:
            result.append({"points": [[round(p, 6) for p in vertex] for vertex in points],
                           "normal": [round(n, 6) for n in normal]})
    return result


def main():
    cuffs = read_model("handcuffs.bbmodel")
    player = read_model("handcuffanim.bbmodel")
    assert cuffs["resolution"] == {"width": 32, "height": 32}
    image = cuffs["textures"][0]["source"].split(",", 1)[1]
    write("textures/item/handcuffs.png", base64.b64decode(image))
    elements = {element["uuid"]: element for element in cuffs["elements"]}
    write_gecko_item(cuffs, elements)
    write_wrists(cuffs, player, elements)


def write_wrists(cuffs, player, elements):
    right, left = cuffs["outliner"][0]["children"]
    data = {
        "poses": wrist_poses(player),
        "right": wrist_mesh(right["children"][0], elements, (3.5, 18.7724, 6.1634)),
        "left": wrist_mesh(left["children"][0], elements, (-5.0067, 18.7663, 6.1764)),
    }
    write("geometry/wrists.json", json.dumps(data, separators=(",", ":")) + "\n")


if __name__ == "__main__":
    main()
