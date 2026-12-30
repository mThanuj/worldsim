package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;

/**
 * Draws what sits on top of the map: province borders, the selected province's outline and a
 * marker with the population for every founding camp. Line widths and marker sizes are constant in
 * screen pixels, whatever the zoom.
 */
public final class OverlayRenderer {

    private static final float BORDER_PIXELS = 1.2f;
    private static final float OUTLINE_PIXELS = 3.0f;
    private static final float MARKER_RADIUS_PIXELS = 9f;
    private static final float MARKER_CORE_PIXELS = 5.5f;
    private static final float LABEL_GAP_PIXELS = 22f;

    private final World world;
    private final HexLayout layout;
    private final float[] borders;
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final SpriteBatch batch = new SpriteBatch();
    private final BitmapFont font = new BitmapFont();
    private final GlyphLayout glyphs = new GlyphLayout();
    private Style style;
    private int outlinedProvince = -1;
    private float[] outline = new float[0];

    public OverlayRenderer(World world, HexLayout layout, Style style) {
        this.world = world;
        this.layout = layout;
        this.style = style;
        this.borders = ProvinceBorders.between(world, layout);
    }

    public void setStyle(Style style) {
        this.style = style;
    }

    /** The font used for labels, so the user interface can share it. */
    public BitmapFont font() {
        return font;
    }

    public void draw(OrthographicCamera camera, CameraModel view, Snapshot snapshot, int selectedProvince) {
        if (selectedProvince != outlinedProvince) {
            outlinedProvince = selectedProvince;
            outline = selectedProvince < 0 ? new float[0] : ProvinceBorders.outline(world, layout, selectedProvince);
        }
        float pixel = (float) (1.0 / view.zoom());
        shapes.setProjectionMatrix(camera.combined);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        shapes.setColor(toColor(style.color("overlay.provinceBorder")));
        lines(borders, BORDER_PIXELS * pixel);
        shapes.setColor(toColor(style.color("overlay.selection")));
        lines(outline, OUTLINE_PIXELS * pixel);
        for (CampSnapshot camp : snapshot.camps()) {
            int home = homeTile(camp.settlementId());
            if (home < 0) {
                continue;
            }
            float x = (float) layout.centerX(home);
            float y = (float) layout.centerY(home);
            shapes.setColor(toColor(style.color("overlay.marker")));
            shapes.circle(x, y, MARKER_RADIUS_PIXELS * pixel, 16);
            shapes.setColor(toColor(style.color("overlay.markerText")));
            shapes.circle(x, y, MARKER_CORE_PIXELS * pixel, 16);
        }
        shapes.end();

        batch.setProjectionMatrix(new Matrix4().setToOrtho2D(0, 0, view.viewWidth(), view.viewHeight()));
        batch.begin();
        for (CampSnapshot camp : snapshot.camps()) {
            int home = homeTile(camp.settlementId());
            if (home < 0) {
                continue;
            }
            double screenX = view.screenX(layout.centerX(home));
            double screenY = view.screenY(layout.centerY(home));
            if (screenX < -50 || screenX > view.viewWidth() + 50 || screenY < -50 || screenY > view.viewHeight() + 50) {
                continue;
            }
            float baseline = (float) (view.viewHeight() - screenY) + LABEL_GAP_PIXELS;
            glyphs.setText(font, Integer.toString(camp.population()));
            float left = (float) screenX - glyphs.width / 2;
            font.setColor(toColor(style.color("overlay.markerText")));
            font.draw(batch, glyphs, left + 1, baseline - 1);
            font.setColor(toColor(style.color("overlay.marker")));
            font.draw(batch, glyphs, left, baseline);
        }
        batch.end();
    }

    private void lines(float[] segments, float width) {
        for (int i = 0; i + 3 < segments.length; i += 4) {
            shapes.rectLine(segments[i], segments[i + 1], segments[i + 2], segments[i + 3], width);
        }
    }

    private int homeTile(int settlementId) {
        for (Settlement settlement : world.settlements()) {
            if (settlement.id() == settlementId && settlement.kind() == SettlementKind.FOUNDING) {
                return settlement.homeTile();
            }
        }
        return -1;
    }

    private static Color toColor(int rgb) {
        return new Color(((rgb >> 16) & 0xff) / 255f, ((rgb >> 8) & 0xff) / 255f, (rgb & 0xff) / 255f, 1f);
    }

    public void dispose() {
        shapes.dispose();
        batch.dispose();
        font.dispose();
    }
}
