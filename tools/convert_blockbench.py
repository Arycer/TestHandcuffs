"""Convert the supplied Blockbench 4.10 files into Forge item and wrist assets."""
import base64
import json
import math
import struct
import zlib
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


def write_item(mesh):
    mesh = [quad for quad in mesh if normals(quad) is not None]
    axes = list(zip(*(vertex[:3] for quad in mesh for vertex in quad)))
    centers = [(min(axis) + max(axis)) / 2 for axis in axes]
    scale = 0.96 / max(max(axis) - min(axis) for axis in axes)
    lines = ["mtllib handcuffs.mtl", "o handcuffs", "usemtl metal"]
    for index, quad in enumerate(mesh):
        for x, y, z, u, v in quad:
            transformed = [(p - center) * scale + 0.5 for p, center in zip((x, y, z), centers)]
            lines.append("v " + " ".join(f"{p:.6f}" for p in transformed))
            lines.append(f"vt {u:.6f} {v:.6f}")
        lines.append("vn " + " ".join(f"{n:.6f}" for n in normals(quad)))
        indices = range(4 * index + 1, 4 * index + 5)
        lines.append("f " + " ".join(f"{i}/{i}/{index + 1}" for i in indices))
    write("models/item/handcuffs.obj", "\n".join(lines) + "\n")
    write("models/item/handcuffs.mtl", "newmtl metal\nKd 1.0 1.0 1.0\nmap_Kd #metal\n")


def wrist_mesh(ring, elements, center):
    # Reorient the closed rings around the long axis of a vanilla player arm.
    quads = mesh_for(ring["children"], elements, {})
    result = []
    for quad in quads:
        points = [[(x - center[0]) * 1.07 / 16, (z - center[2]) / 16 + 9.25 / 16,
                   -(y - center[1]) * 1.07 / 16, u, v] for x, y, z, u, v in quad]
        normal = normals(points)
        if normal is not None:
            result.append({"points": [[round(p, 6) for p in vertex] for vertex in points],
                           "normal": [round(n, 6) for n in normal]})
    return result


def write_key_sprite():
    art = (
        "................",
        ".........####...",
        "........#lsls#..",
        "........#l..s#..",
        "........#l..s#..",
        ".......#lsssd#..",
        "......#lssd##...",
        ".....#lsdd#.....",
        "....#lsd##......",
        "...#lsds#.......",
        "..#lsdd#........",
        ".#lsd#.#........",
        ".#ldsd#.........",
        ".#dd##..........",
        "..##............",
        "................",
    )
    palette = {".": (0, 0, 0, 0), "#": (54, 45, 37, 255), "l": (255, 223, 145, 255),
               "s": (220, 162, 76, 255), "d": (154, 102, 52, 255)}

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data))

    raster = b"".join(b"\0" + b"".join(bytes(palette[p]) for p in row) for row in art)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", 16, 16, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raster)) + chunk(b"IEND", b"")
    write("textures/item/handcuff_key.png", png)


def main():
    cuffs = read_model("handcuffs.bbmodel")
    player = read_model("handcuffanim.bbmodel")
    assert cuffs["resolution"] == {"width": 32, "height": 32}
    image = cuffs["textures"][0]["source"].split(",", 1)[1]
    write("textures/item/handcuffs.png", base64.b64decode(image))
    elements = {element["uuid"]: element for element in cuffs["elements"]}
    write_item(mesh_for(cuffs["outliner"], elements, keyframe_rotations(cuffs)["open"]))
    right, left = cuffs["outliner"][0]["children"]
    data = {
        "poses": keyframe_rotations(player),
        "right": wrist_mesh(right["children"][0], elements, (3.5, 18.7724, 6.1634)),
        "left": wrist_mesh(left["children"][0], elements, (-5.0067, 18.7663, 6.1764)),
    }
    write("geometry/wrists.json", json.dumps(data, separators=(",", ":")) + "\n")
    write_key_sprite()


if __name__ == "__main__":
    main()
