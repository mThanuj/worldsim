package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import worldsim.world.HexGrid;

/**
 * Every hex of the map as filled triangles in a few cached meshes (a mesh holds at most about
 * 65,000 vertices, so the tiles are split into chunks). Drawing is one call per chunk; changing the
 * colours rewrites the vertex colours only.
 */
public final class MapMesh {

    static final int TILES_PER_CHUNK = 4_500;
    private static final int VERTICES_PER_TILE = 7;
    private static final int INDICES_PER_TILE = 18;
    /** x, y, z and a packed colour. */
    private static final int FLOATS_PER_VERTEX = 4;
    private static final int COLOR_OFFSET = 3;

    private static final String VERTEX_SHADER = """
            attribute vec4 a_position;
            attribute vec4 a_color;
            uniform mat4 u_projTrans;
            varying vec4 v_color;
            void main() {
                v_color = a_color;
                v_color.a = v_color.a * (255.0 / 254.0);
                gl_Position = u_projTrans * a_position;
            }
            """;
    private static final String FRAGMENT_SHADER = """
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec4 v_color;
            void main() {
                gl_FragColor = v_color;
            }
            """;

    private final int tileCount;
    private final Mesh[] meshes;
    private final float[][] vertices;
    private final ShaderProgram shader;

    public MapMesh(HexGrid grid, HexLayout layout) {
        this.tileCount = grid.size();
        int chunks = (tileCount + TILES_PER_CHUNK - 1) / TILES_PER_CHUNK;
        this.meshes = new Mesh[chunks];
        this.vertices = new float[chunks][];
        for (int chunk = 0; chunk < chunks; chunk++) {
            int first = chunk * TILES_PER_CHUNK;
            int tiles = Math.min(TILES_PER_CHUNK, tileCount - first);
            vertices[chunk] = new float[tiles * VERTICES_PER_TILE * FLOATS_PER_VERTEX];
            short[] indices = new short[tiles * INDICES_PER_TILE];
            for (int t = 0; t < tiles; t++) {
                writeTile(vertices[chunk], indices, t, layout, first + t);
            }
            Mesh mesh = new Mesh(
                    true, vertices[chunk].length / FLOATS_PER_VERTEX, indices.length,
                    VertexAttribute.Position(), VertexAttribute.ColorPacked());
            mesh.setIndices(indices);
            mesh.setVertices(vertices[chunk]);
            meshes[chunk] = mesh;
        }
        this.shader = new ShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        if (!shader.isCompiled()) {
            throw new IllegalStateException("map shader failed to compile: " + shader.getLog());
        }
    }

    private static void writeTile(float[] vertices, short[] indices, int local, HexLayout layout, int tile) {
        int base = local * VERTICES_PER_TILE;
        double cx = layout.centerX(tile);
        double cy = layout.centerY(tile);
        put(vertices, base, cx, cy);
        for (int k = 0; k < 6; k++) {
            put(vertices, base + 1 + k, cx + layout.cornerOffsetX(k), cy + layout.cornerOffsetY(k));
        }
        int at = local * INDICES_PER_TILE;
        for (int k = 0; k < 6; k++) {
            indices[at++] = (short) base;
            indices[at++] = (short) (base + 1 + k);
            indices[at++] = (short) (base + 1 + (k + 1) % 6);
        }
    }

    private static void put(float[] vertices, int vertex, double x, double y) {
        int at = vertex * FLOATS_PER_VERTEX;
        vertices[at] = (float) x;
        vertices[at + 1] = (float) y;
        vertices[at + 2] = 0f;
    }

    /** Paints every tile; {@code colors} holds one 0xRRGGBB per tile. */
    public void setColors(int[] colors) {
        if (colors.length != tileCount) {
            throw new IllegalArgumentException("expected " + tileCount + " colours but got " + colors.length);
        }
        for (int chunk = 0; chunk < meshes.length; chunk++) {
            float[] chunkVertices = vertices[chunk];
            int first = chunk * TILES_PER_CHUNK;
            int tiles = chunkVertices.length / (VERTICES_PER_TILE * FLOATS_PER_VERTEX);
            for (int t = 0; t < tiles; t++) {
                int rgb = colors[first + t];
                float packed = Color.toFloatBits((rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff, 255);
                int base = t * VERTICES_PER_TILE;
                for (int v = 0; v < VERTICES_PER_TILE; v++) {
                    chunkVertices[(base + v) * FLOATS_PER_VERTEX + COLOR_OFFSET] = packed;
                }
            }
            meshes[chunk].setVertices(chunkVertices);
        }
    }

    public void render(Matrix4 projection) {
        shader.bind();
        shader.setUniformMatrix("u_projTrans", projection);
        for (Mesh mesh : meshes) {
            mesh.render(shader, GL20.GL_TRIANGLES);
        }
    }

    public int chunkCount() {
        return meshes.length;
    }

    /** The packed colour stored for a tile, for tests. */
    float colorBits(int tile) {
        int chunk = tile / TILES_PER_CHUNK;
        int local = tile % TILES_PER_CHUNK;
        return vertices[chunk][(local * VERTICES_PER_TILE) * FLOATS_PER_VERTEX + COLOR_OFFSET];
    }

    public void dispose() {
        for (Mesh mesh : meshes) {
            mesh.dispose();
        }
        shader.dispose();
    }
}
