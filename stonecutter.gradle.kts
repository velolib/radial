// This is the Stonecutter controller project, which must not be buildable.
// The mod itself is built by build.gradle.kts, once per version
plugins {
    id("dev.kikugie.stonecutter")
    id("com.diffplug.spotless") version "8.12.0"
    id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
}

// The version currently present in src/. Switch it with the "Set active project to ..." tasks,
// and switch back to the VCS version (see settings.gradle.kts) before committing
stonecutter active "26.4.1"

// Publishes the oldest version first, so the newest one ends up on top of Modrinth's version list
stonecutter tasks {
    order("publishModrinth")
}

// See https://stonecutter.kikugie.dev/wiki/config/params
stonecutter parameters {
    replacements {
        // 26.4 moved the mouse position and partial tick into GuiGraphicsExtractor, so the render methods
        // only take the graphics. These come before the 26.1 renames so the method names below still match.
        // The lookbehinds keep the method name and graphics parameter out of the match, which leaves
        // helpers that only take the graphics alone
        regex(current.parsed >= "26.4") {
            replace(
                """(?<=GuiGraphics(?:Extractor)? graphics), int mouseX, int mouseY, float delta(?=\))""", "",
                """(?<=\b(?:extractRenderState|extractWidgetRenderState|extractContents|extractListItems|extractBackground)\((?:@NonNull )?GuiGraphicsExtractor graphics)(?=\))""",
                ", int mouseX, int mouseY, float delta",
            )
            replace(
                """(?<=\(graphics), mouseX, mouseY, delta(?=\))""", "",
                """(?<=\b(?:extractRenderState|extractWidgetRenderState|extractListItems)\(graphics)(?=\))""",
                ", mouseX, mouseY, delta",
            )
            // List entries get whether they're hovered instead
            replace(
                """(?<=GuiGraphics(?:Extractor)? graphics), int mouseX, int mouseY, boolean hovered, float delta(?=\))""",
                ", boolean hovered",
                """(?<=\bextractContent\((?:@NonNull )?GuiGraphicsExtractor graphics), boolean hovered(?=\))""",
                ", int mouseX, int mouseY, boolean hovered, float delta",
            )
        }
        string(current.parsed >= "26.4") {
            replace("import net.minecraft.client.renderer.RenderPipelines;", "import net.minecraft.client.gui.GuiPipeline;")
            replace("RenderPipelines.GUI_TEXTURED", "GuiPipeline.TEXTURED")
            replace(".isHoveredOrFocused()", ".isHighlighted()")
            replace("new KeyEvent(scancode, keycode, 0)", "new KeyEvent(scancode, keycode, 0, false)")
            replace(
                "import net.minecraft.client.renderer.texture.DynamicTexture;",
                "import net.minecraft.client.renderer.texture.TextureResources;",
            )
        }

        // 26.1 renamed GUI rendering to render state extraction, and Fabric API switched to Mojang names
        string(current.parsed >= "26.1") {
            replace("keybinding.v1.KeyBindingHelper", "keymapping.v1.KeyMappingHelper")
            replace("KeyBindingHelper.registerKeyBinding(", "KeyMappingHelper.registerKeyMapping(")
            replace("KeyBindingHelper.getBoundKeyOf(", "KeyMappingHelper.getBoundKeyOf(")
            replace("graphics.drawString(", "graphics.text(")
            replace("graphics.drawCenteredString(", "graphics.centeredText(")
            replace("graphics.renderItem(", "graphics.item(")
            replace("graphics.renderFakeItem(", "graphics.fakeItem(")
            replace("graphics.renderOutline(", "graphics.outline(")
        }
        regex(current.parsed >= "26.1") {
            replace("""\bGuiGraphics\b""", "GuiGraphicsExtractor", """\bGuiGraphicsExtractor\b""", "GuiGraphics")
            replace("""\brender\(""", "extractRenderState(", """\bextractRenderState\(""", "render(")
            replace("""\brenderWidget\(""", "extractWidgetRenderState(", """\bextractWidgetRenderState\(""", "renderWidget(")
            replace("""\brenderContents\(""", "extractContents(", """\bextractContents\(""", "renderContents(")
            replace("""\brenderContent\(""", "extractContent(", """\bextractContent\(""", "renderContent(")
            replace("""\brenderListItems\(""", "extractListItems(", """\bextractListItems\(""", "renderListItems(")
            replace("""\brenderBackground\(""", "extractBackground(", """\bextractBackground\(""", "renderBackground(")
            replace(
                """\brenderBlurredBackground\(""", "extractBlurredBackground(",
                """\bextractBlurredBackground\(""", "renderBlurredBackground(",
            )
        }

        // 26.2 moved screen handling from Minecraft to Minecraft#gui, and the overlay message to Gui#hud
        string(current.parsed >= "26.2") {
            replace(".getToastManager()", ".gui.toastManager()")
            replace(".gui.setOverlayMessage(", ".gui.hud.setOverlayMessage(")
        }
        // Regex targets are literal (no group references). The lookbehinds keep calls that already go
        // through `gui` intact, including the ones the formatter splits over multiple lines, and limit
        // the screen field to the Minecraft instance so package names like `ui.screen` are left alone
        regex(current.parsed >= "26.2") {
            replace(
                """(?<!\.gui\s{0,64})\.setScreen\(""", ".gui.setScreen(",
                """\.gui\s*\.setScreen\(""", ".setScreen(",
            )
            replace(
                """(?<=\b(?:minecraft|client|mc)|getInstance\(\))\.screen\b(?!\s*\()""", ".gui.screen()",
                """\.gui\.screen\(\)""", ".screen",
            )
        }

        // 26.3 replaced GLFW with SDL. The import is swapped here since the formatter rejects imports
        // split by Stonecutter comments, the calls themselves are in version blocks
        string(current.parsed >= "26.3") {
            replace("InputConstants.Type.KEYSYM", "InputConstants.Type.KEYBOARD")
            replace("import org.lwjgl.glfw.GLFW;", "import org.lwjgl.sdl.SDLMouse;")
        }
    }
}

// Formats the shared sources in src/ once, here instead of in every version project.
// The generated copies in versions/ have their own Stonecutter comments applied, which shouldn't be touched.
// Spotless applies the base plugin for its check task, which Stonecutter warns about, but it's harmless
repositories {
    mavenCentral()
}

spotless {
    java {
        target("src/main/java/**/*.java")
        palantirJavaFormat()
        // Palantir spaces out `//?` and splits `*///?` over two lines, which Stonecutter can't parse
        replaceRegex("Stonecutter comments", """// \?""", "//?")
        replaceRegex("Stonecutter block ends", """([ \t]*)\*/\n[ \t]*//\?""", "\$1*///?")
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}
