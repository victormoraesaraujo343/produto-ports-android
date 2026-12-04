"""Peças 3D do app (cartucho, cartão, CD e capinha), modeladas por código.

  flatpak run org.blender.Blender -b -P ferramentas/3d/pecas.py -- <pasta de saída> [previa]

Grade de 120 x 150 vista de frente, a mesma de ui/Objeto.kt (y pra baixo); 1 unidade = 0,01 m.
Saída: pecas.blend, <peca>.bin (malha pro app), imagens/<peca>_<tema>.png (a peça parada) e matcap_*.png.
"""
import bpy, bmesh, math, os, struct, sys
from mathutils import Vector

ARGS = sys.argv[sys.argv.index("--") + 1:]
SAIDA = ARGS[0]; PREVIA = "previa" in ARGS
os.makedirs(f"{SAIDA}/imagens", exist_ok=True)
U = 0.01
MATERIAIS = ["casca", "etiqueta", "metal", "escuro", "disco"]

def x(v): return (v - 60) * U
def y(v): return (75 - v) * U

bpy.ops.wm.read_factory_settings(use_empty=True)
cena = bpy.context.scene

# ------------------------------------------------------------------ materiais
def mat(nome, cor, aspero=.45, metal=0., verniz=0.):
    m = bpy.data.materials.new(nome); m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*cor, 1); b.inputs["Roughness"].default_value = aspero
    b.inputs["Metallic"].default_value = metal; b.inputs["Coat Weight"].default_value = verniz
    b.inputs["Coat Roughness"].default_value = .08
    return m
M = {
    "casca": mat("casca", (.085, .112, .118), .36),
    "etiqueta": mat("etiqueta", (.5, .5, .5), .5, 0, .25),
    "metal": mat("metal", (.83, .60, .28), .28, 1),
    "escuro": mat("escuro", (.018, .024, .026), .6),
    "disco": mat("disco", (.74, .76, .80), .18, 1),
}
CASCAS = {"escuro": (.085, .112, .118), "claro": (.60, .63, .62)}

def plastico(m):
    """Grão fino de injeção: quebra o reflexo chapado sem virar textura."""
    n = m.node_tree; b = n.nodes["Principled BSDF"]; r = n.nodes.new("ShaderNodeTexNoise"); r.inputs["Scale"].default_value = 420; r.inputs["Detail"].default_value = 2
    u = n.nodes.new("ShaderNodeBump"); u.inputs["Strength"].default_value = .045; u.inputs["Distance"].default_value = .002
    n.links.new(r.outputs[0], u.inputs["Height"]); n.links.new(u.outputs["Normal"], b.inputs["Normal"])
plastico(M["casca"])

def arco_iris(m):
    """Trilhas do CD: cor em leque em volta do furo, forte em duas faixas opostas."""
    n = m.node_tree; b = n.nodes["Principled BSDF"]; g = n.nodes.new("ShaderNodeNewGeometry"); sp = n.nodes.new("ShaderNodeSeparateXYZ"); t = n.nodes.new("ShaderNodeTexCoord")
    n.links.new(t.outputs["Object"], sp.inputs[0]); a = n.nodes.new("ShaderNodeMath"); a.operation = "ARCTAN2"; n.links.new(sp.outputs[1], a.inputs[0]); n.links.new(sp.outputs[0], a.inputs[1])
    f = n.nodes.new("ShaderNodeMath"); f.operation = "MULTIPLY"; f.inputs[1].default_value = 1 / math.pi; n.links.new(a.outputs[0], f.inputs[0])
    fr = n.nodes.new("ShaderNodeMath"); fr.operation = "FRACT"; n.links.new(f.outputs[0], fr.inputs[0]); c = n.nodes.new("ShaderNodeValToRGB"); e = c.color_ramp.elements
    cores = [(0, (.50, .53, .58)), (.12, (.86, .88, .90)), (.22, (.95, .62, .55)), (.29, (.96, .90, .56)), (.36, (.56, .92, .72)), (.43, (.52, .74, .98)), (.50, (.80, .62, .96)), (.60, (.88, .89, .92)), (.80, (.44, .47, .52)), (1, (.50, .53, .58))]
    e[0].position, e[0].color = cores[0][0], (*cores[0][1], 1); e[1].position, e[1].color = cores[-1][0], (*cores[-1][1], 1)
    for pos, cor in cores[1:-1]: k = e.new(pos); k.color = (*cor, 1)
    n.links.new(fr.outputs[0], c.inputs[0]); n.links.new(c.outputs[0], b.inputs["Base Color"])
arco_iris(M["disco"])

# ------------------------------------------------------------------ formas
def arco(pts, cx, cy, r, a0, a1, n=10):
    for i in range(n + 1):
        a = math.radians(a0 + (a1 - a0) * i / n); pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))

def retangulo(x0, y0, x1, y1, r, n=8):
    """Cantos arredondados; r pode ser um número ou (se, sd, id, ie)."""
    se, sd, id_, ie = (r,) * 4 if not isinstance(r, tuple) else r
    p = []
    arco(p, x0 + se, y0 + se, se, 180, 270, n); arco(p, x1 - sd, y0 + sd, sd, 270, 360, n)
    arco(p, x1 - id_, y1 - id_, id_, 0, 90, n); arco(p, x0 + ie, y1 - ie, ie, 90, 180, n)
    return p

def solido(nome, pts, z0, z1, material="casca", colecao=None):
    """Prisma do contorno (na grade, y pra baixo) entre z0 e z1 (em unidades; + é pra frente)."""
    limpos = [p for i, p in enumerate(pts) if math.dist(p, pts[i - 1]) > 1e-4]
    me = bpy.data.meshes.new(nome); bm = bmesh.new()
    base = [bm.verts.new((x(a), y(b), z0 * U)) for a, b in limpos]
    f = bm.faces.new(base); bm.normal_update()
    r = bmesh.ops.extrude_face_region(bm, geom=[f])
    bmesh.ops.translate(bm, vec=(0, 0, (z1 - z0) * U), verts=[v for v in r["geom"] if isinstance(v, bmesh.types.BMVert)])
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces); bm.to_mesh(me); bm.free()
    me.materials.append(M[material])
    o = bpy.data.objects.new(nome, me); cena.collection.objects.link(o); return o

def aplicar(o):
    bpy.context.view_layer.objects.active = o
    for m in list(o.modifiers): bpy.ops.object.modifier_apply({"object": o} if False else {}, modifier=m.name) if False else None
    dg = bpy.context.evaluated_depsgraph_get(); novo = bpy.data.meshes.new_from_object(o.evaluated_get(dg)); o.modifiers.clear(); o.data = novo; return o

def cortar(o, *cortes):
    for c in cortes:
        m = o.modifiers.new("corte", "BOOLEAN"); m.object = c; m.operation = "DIFFERENCE"; m.solver = "EXACT"
        aplicar(o); bpy.data.objects.remove(c)
    return o

def chanfrar(o, larg, seg=3, ang=32):
    m = o.modifiers.new("chanfro", "BEVEL"); m.width = larg * U; m.segments = seg; m.limit_method = "ANGLE"; m.angle_limit = math.radians(ang); m.harden_normals = False
    return aplicar(o)

def etiqueta(nome, pts, z, caixa, material="etiqueta"):
    """Plano com UV 0..1 na `caixa` (x0,y0,x1,y1): é onde o app põe a capa."""
    me = bpy.data.meshes.new(nome); bm = bmesh.new(); uv = bm.loops.layers.uv.new("uv")
    limpos = [p for i, p in enumerate(pts) if math.dist(p, pts[i - 1]) > 1e-4]
    f = bm.faces.new([bm.verts.new((x(a), y(b), z * U)) for a, b in limpos]); bm.normal_update()
    if f.normal.z < 0: f.normal_flip()
    x0, y0, x1, y1 = caixa
    for l in f.loops:
        a, b = l.vert.co.x / U + 60, 75 - l.vert.co.y / U
        l[uv].uv = ((a - x0) / (x1 - x0), (b - y0) / (y1 - y0))
    bm.to_mesh(me); bm.free(); me.materials.append(M[material])
    o = bpy.data.objects.new(nome, me); cena.collection.objects.link(o); return o

def juntar(nome, *objs):
    for o in objs:
        if "uv" not in o.data.uv_layers: o.data.uv_layers.new(name="uv")
    bpy.ops.object.select_all(action="DESELECT")
    for o in objs: o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]; bpy.ops.object.join()
    o = bpy.context.view_layer.objects.active; o.name = nome
    for p in o.data.polygons: p.use_smooth = True
    m = o.modifiers.new("normais", "WEIGHTED_NORMAL"); m.keep_sharp = True
    return o

# ------------------------------------------------------------------ cartucho
def cartucho():
    c = []
    arco(c, 30, 26, 22, 180, 270, 16); arco(c, 90, 26, 22, 270, 360, 16)
    arco(c, 106, 120, 6, 0, 90, 6); c.append((102, 126)); arco(c, 96, 140, 6, 0, 90, 6); arco(c, 24, 140, 6, 90, 180, 6); c.append((18, 126)); arco(c, 14, 120, 6, 90, 180, 6)
    corpo = solido("corpo", c, -10, 10)
    ex, ey, fx, fy = 13.8, 16.5, 106.2, 100.5
    cortar(corpo, solido("rec", retangulo(ex - 1.2, ey - 1.2, fx + 1.2, fy + 1.2, (10.5, 10.5, 5, 5)), 8.4, 14))
    # pegadas laterais e sulcos do encaixe
    for i in range(5): cortar(corpo, solido("s", retangulo(36.5 + i * 11, 129, 39.5 + i * 11, 141, 1.45, 5), 8.6, 14))
    for i in range(4):
        for a, b in ((5, 9.6), (110.4, 115)): cortar(corpo, solido("p", retangulo(a, 58 + i * 8, b, 61.6 + i * 8, .6, 3), -6, 6))
    # boca dos contatos, embaixo, e parafuso atrás
    cortar(corpo, solido("boca", [(24, 138), (96, 138), (96, 150), (24, 150)], -5, 5))
    cortar(corpo, solido("par", retangulo(54, 60, 66, 72, 5.98, 10), -14, -8.6))
    chanfrar(corpo, 2.1, 4)
    partes = [corpo, etiqueta("et", retangulo(ex, ey, fx, fy, (9, 9, 4, 4)), 8.7, (ex, ey, fx, fy))]
    partes.append(solido("placa", [(26, 134), (94, 134), (94, 145), (26, 145)], -1, 1, "escuro"))
    for i in range(12): partes.append(solido("c", retangulo(28.5 + i * 5.4, 137, 32 + i * 5.4, 145, .5, 2), 1, 1.35, "metal"))
    partes.append(chanfrar(solido("cab", retangulo(56, 62, 64, 70, 3.98, 10), -9.8, -8.4, "metal"), .4, 2))
    return juntar("cartucho", *partes)

# ------------------------------------------------------------------ cartão
def cartao():
    c = []
    arco(c, 18, 12, 8, 180, 270, 8); arco(c, 88.5, 7, 3, 270, 315, 4); arco(c, 107, 25, 3, 315, 360, 4)
    arco(c, 102, 138, 8, 0, 90, 8); arco(c, 18, 138, 8, 90, 180, 8)
    corpo = solido("corpo", c, -5, 5)
    ex, ey, fx, fy = 16.8, 18.8, 103.2, 126.8
    cortar(corpo, solido("rec", retangulo(ex - 1, ey - 1, fx + 1, fy + 1, 5.8), 3.9, 9))
    cortar(corpo, solido("fenda", retangulo(22, 10.3, 80, 13.3, 1.45, 6), 4, 9))
    cortar(corpo, solido("seta", [(53, 132), (67, 132), (60, 139.5)], 4, 9))
    cortar(corpo, solido("trava", retangulo(6, 40, 12.2, 52, .8, 3), -2.5, 2.5))
    cortar(corpo, solido("tras", retangulo(22, 106, 98, 141, 3), -9, -4))
    chanfrar(corpo, 1.5, 4)
    partes = [corpo, etiqueta("et", retangulo(ex, ey, fx, fy, 5), 4.15, (ex, ey, fx, fy))]
    for i in range(8): partes.append(solido("c", retangulo(25 + i * 9, 110, 31.6 + i * 9, 138, 1, 3), -4.35, -3.9, "metal"))
    return juntar("cartao", *partes)

# ------------------------------------------------------------------ CD e capinha
def anel(nome, r0, r1, z0, z1, material, n=96):
    o = solido(nome, [(60 + r1 * math.cos(2 * math.pi * i / n), 75 + r1 * math.sin(2 * math.pi * i / n)) for i in range(n)], z0, z1, material)
    return cortar(o, solido("furo", [(60 + r0 * math.cos(2 * math.pi * i / 64), 75 + r0 * math.sin(2 * math.pi * i / 64)) for i in range(64)], z0 - 2, z1 + 2, material))

def cd():
    """Centro em (60, 75). A capa vai impressa na face da frente; atrás, o lado gravado."""
    corpo = chanfrar(anel("corpo", 7.2, 54, -.75, .75, "disco"), .22, 2)
    n = 96; me = bpy.data.meshes.new("face"); bm = bmesh.new(); uv = bm.loops.layers.uv.new("uv")
    def volta(r): return [bm.verts.new((r * math.cos(2 * math.pi * i / n) * U, r * math.sin(2 * math.pi * i / n) * U, .8 * U)) for i in range(n)]
    d, f = volta(12.5), volta(52.6)
    for i in range(n):
        fa = bm.faces.new((d[i], f[i], f[(i + 1) % n], d[(i + 1) % n]))
        for l in fa.loops: l[uv].uv = (l.vert.co.x / U / 108 + .5, .5 - l.vert.co.y / U / 108)
    bm.to_mesh(me); bm.free(); me.materials.append(M["etiqueta"])
    face = bpy.data.objects.new("face", me); cena.collection.objects.link(face)
    return juntar("cd", corpo, face)

def capinha():
    """Estojo fino com a capa na frente; o CD sai pela direita."""
    corpo = solido("corpo", retangulo(4, 6, 98, 144, 4), -4, 4)
    ex, ey, fx, fy = 14.5, 9.5, 95, 140.5
    cortar(corpo, solido("rec", retangulo(ex - .8, ey - .8, fx + .8, fy + .8, 2.6), 3.1, 8))
    cortar(corpo, solido("lombada", retangulo(8.6, 12, 10.2, 138, .75, 4), 3.1, 8))
    cortar(corpo, solido("boca", [(90, 14), (104, 14), (104, 136), (90, 136)], -1.6, 1.6))
    chanfrar(corpo, 1.1, 4)
    return juntar("capinha", corpo, etiqueta("et", retangulo(ex, ey, fx, fy, 2), 3.35, (ex, ey, fx, fy)))

PECAS = {"cartucho": cartucho(), "cartao": cartao(), "cd": cd(), "capinha": capinha()}

# ------------------------------------------------------------------ malha pro app
def exportar(nome, o):
    """Little-endian: nº de grupos; por grupo: material (int), nº de vértices (int), e por vértice pos3 normal3 uv2 (float)."""
    dg = bpy.context.evaluated_depsgraph_get(); me = o.evaluated_get(dg).to_mesh(); me.calc_loop_triangles()
    uv = me.uv_layers["uv"]; grupos = {}
    nomes = [s.material.name for s in o.material_slots]
    for t in me.loop_triangles:
        g = grupos.setdefault(MATERIAIS.index(nomes[t.material_index]), bytearray())
        for li in t.loops:
            p = me.vertices[me.loops[li].vertex_index].co; n = me.corner_normals[li].vector; c = uv.data[li].uv
            g += struct.pack("<8f", *p, *n, *c)
    with open(f"{SAIDA}/{nome}.bin", "wb") as f:
        f.write(struct.pack("<i", len(grupos)))
        for m, b in sorted(grupos.items()): f.write(struct.pack("<ii", m, len(b) // 32)); f.write(b)
    print("MALHA", nome, sum(len(b) // 96 for b in grupos.values()), "triângulos")
for n, o in PECAS.items(): exportar(n, o)

# ------------------------------------------------------------------ luz de estúdio
def area(pos, alvo, tam, forca, cor=(1, 1, 1), tam2=None):
    l = bpy.data.lights.new("l", "AREA"); l.energy = forca; l.size = tam; l.color = cor
    if tam2: l.shape = "RECTANGLE"; l.size_y = tam2
    o = bpy.data.objects.new("l", l); o.location = pos; o.rotation_euler = (Vector(alvo) - Vector(pos)).to_track_quat("-Z", "Y").to_euler(); cena.collection.objects.link(o); return o
area((-.95, 1.35, 1.15), (.05, -.1, 0), .7, 24, (1, .98, .94))      # principal: perto, pra cair de cima à esquerda até embaixo à direita
area((1.5, -.2, 1.3), (.2, 0, 0), .8, 4.5, (.72, .92, 1))           # preenchimento frio
area((-.1, 1.5, .12), (0, .4, 0), 1.6, 14, (1, 1, 1), .16)          # fio de luz na quina de cima
area((-1.35, .1, .15), (-.4, 0, 0), .16, 7, (1, 1, 1), 1.5)         # fio de luz na quina da esquerda
area((0, -1.5, .5), (0, -.5, 0), 1.4, 2.2, (.6, .95, 1), .3)        # rebatida de baixo
w = bpy.data.worlds.new("w"); w.use_nodes = True; w.node_tree.nodes["Background"].inputs[0].default_value = (.5, .58, .62, 1); w.node_tree.nodes["Background"].inputs[1].default_value = .2; cena.world = w

cam = bpy.data.cameras.new("cam"); cam.type = "ORTHO"; co = bpy.data.objects.new("cam", cam); co.location = (0, 0, 5); cena.collection.objects.link(co); cena.camera = co
cena.render.engine = "CYCLES"; cena.cycles.samples = 48 if PREVIA else 256; cena.cycles.use_denoising = True
cena.render.film_transparent = True; cena.view_settings.view_transform = "Standard"; cena.render.image_settings.file_format = "PNG"; cena.render.image_settings.color_mode = "RGBA"

def foto(arquivo, visiveis, larg, alt, escala, giro=(0, 0, 0)):
    for o in PECAS.values(): o.hide_render = o not in visiveis
    for o in visiveis: o.rotation_euler = giro
    cena.render.resolution_x, cena.render.resolution_y = larg, alt; cam.ortho_scale = escala
    cena.render.filepath = arquivo; bpy.ops.render.render(write_still=True)
    for o in visiveis: o.rotation_euler = (0, 0, 0)

def tema(nome): M["casca"].node_tree.nodes["Principled BSDF"].inputs["Base Color"].default_value = (*CASCAS[nome], 1)

# ------------------------------------------------------------------ luz da etiqueta, pra ir por cima da capa
import numpy as np
JANELA = {"cartucho": (13.8, 16.5, 106.2, 100.5), "cartao": (16.8, 18.8, 103.2, 126.8), "capinha": (14.5, 9.5, 95, 140.5), "cd": (6, 21, 114, 129)}
def luz(peca, t, k):
    """A etiqueta é cinza liso no render: o que varia nela é só luz. Vira branco ou preto com transparência."""
    im = bpy.data.images.load(f"{SAIDA}/imagens/{peca}_{t}.png"); L, A = im.size
    a = np.array(im.pixels[:], dtype=np.float32).reshape(A, L, 4)[::-1]
    x0, y0, x1, y1 = (round(v * k) for v in JANELA[peca]); r = a[y0:y1, x0:x1, :3].mean(axis=2)
    if peca == "cd":
        yy, xx = np.mgrid[0:r.shape[0], 0:r.shape[1]]; d = np.hypot(xx - r.shape[1] / 2, yy - r.shape[0] / 2) / k; ok = (d > 13.5) & (d < 51.8)
    else: ok = np.ones_like(r, bool)
    ref = np.median(r[ok]); v = r / ref
    s = np.zeros((*r.shape, 4), np.float32); claro = v > 1
    s[..., :3] = claro[..., None]; s[..., 3] = np.where(claro, np.clip((v - 1) * .62, 0, .5), np.clip((1 - v) * .85, 0, .6)) * ok
    o = bpy.data.images.new("luz", r.shape[1], r.shape[0], alpha=True); o.pixels = s[::-1].ravel().tolist(); o.filepath_raw = f"{SAIDA}/imagens/luz_{peca}.png"; o.file_format = "PNG"; o.save()

k = 2 if PREVIA else 5
for t in CASCAS:
    tema(t)
    for n in PECAS:
        foto(f"{SAIDA}/imagens/{n}_{t}.png", [PECAS[n]], 120 * k, 150 * k, 1.5)
        if t == "escuro": luz(n, t, k)
if PREVIA:
    tema("escuro")
    for n, o in PECAS.items():
        foto(f"{SAIDA}/imagens/giro_{n}.png", [o], 360, 450, 1.8, (math.radians(-14), math.radians(38), 0))
        foto(f"{SAIDA}/imagens/tras_{n}.png", [o], 360, 450, 1.8, (math.radians(-10), math.radians(205), 0))

# ------------------------------------------------------------------ matcaps: a mesma luz, numa esfera
bpy.ops.mesh.primitive_uv_sphere_add(segments=96, ring_count=64, radius=.5); esf = bpy.context.active_object; bpy.ops.object.shade_smooth()
for o in PECAS.values(): o.hide_render = True
def matcap(nome, material):
    esf.data.materials.clear(); esf.data.materials.append(M[material]); cena.render.resolution_x = cena.render.resolution_y = 256; cam.ortho_scale = 1.0
    cena.render.filepath = f"{SAIDA}/matcap_{nome}.png"; bpy.ops.render.render(write_still=True)
for t in CASCAS: tema(t); matcap(f"casca_{t}", "casca")
matcap("metal", "metal"); matcap("disco", "disco"); matcap("escuro", "escuro")
esf.hide_render = True; bpy.data.objects.remove(esf); tema("escuro")
for i, o in enumerate(PECAS.values()): o.hide_render = False; o.location.x = (i - 1.5) * 1.4
bpy.ops.wm.save_as_mainfile(filepath=f"{SAIDA}/pecas.blend")
print("PRONTO")
