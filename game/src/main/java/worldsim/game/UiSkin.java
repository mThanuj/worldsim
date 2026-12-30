package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;

/**
 * Builds the scene2d skin in code from the libGDX default font and solid colours, so the viewer
 * needs no asset files. The skin owns its font and texture; disposing the skin disposes both.
 */
public final class UiSkin {

    private static final float FONT_SCALE = 1.15f;
    private static final float PANEL_ALPHA = 0.92f;

    private UiSkin() {}

    public static Skin create(Style style) {
        Skin skin = new Skin();
        BitmapFont font = new BitmapFont();
        font.getData().setScale(FONT_SCALE);
        skin.add("default-font", font, BitmapFont.class);

        Pixmap pixel = new Pixmap(1, 1, Pixmap.Format.RGBA8888);
        pixel.setColor(Color.WHITE);
        pixel.fill();
        skin.add("white", new Texture(pixel));
        pixel.dispose();

        Color text = color(style.color("ui.text"), 1f);
        skin.add("default", new Label.LabelStyle(font, text));
        skin.add("panel", skin.newDrawable("white", color(style.color("ui.panel"), PANEL_ALPHA)), Drawable.class);

        TextButton.TextButtonStyle button = new TextButton.TextButtonStyle();
        button.font = font;
        button.fontColor = text;
        button.up = skin.newDrawable("white", color(style.color("ui.button"), 1f));
        button.down = skin.newDrawable("white", color(style.color("ui.accent"), 1f));
        button.checked = skin.newDrawable("white", color(style.color("ui.buttonActive"), 1f));
        button.over = skin.newDrawable("white", color(style.color("ui.button"), 1f).lerp(Color.WHITE, 0.15f));
        skin.add("default", button);

        TextField.TextFieldStyle field = new TextField.TextFieldStyle();
        field.font = font;
        field.fontColor = text;
        field.cursor = skin.newDrawable("white", text);
        field.selection = skin.newDrawable("white", color(style.color("ui.accent"), 0.6f));
        field.background = skin.newDrawable("white", color(style.color("ui.background"), 1f));
        skin.add("default", field);
        return skin;
    }

    static Color color(int rgb, float alpha) {
        return new Color(((rgb >> 16) & 0xff) / 255f, ((rgb >> 8) & 0xff) / 255f, (rgb & 0xff) / 255f, alpha);
    }
}
