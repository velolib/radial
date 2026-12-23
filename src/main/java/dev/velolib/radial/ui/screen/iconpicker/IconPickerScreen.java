package dev.velolib.radial.ui.screen.iconpicker;

import com.mojang.blaze3d.platform.InputConstants;
import dev.velolib.radial.ui.screen.iconpicker.tabs.*;
import dev.velolib.radial.util.IconHistory;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

public class IconPickerScreen extends Screen {
    private final Screen parent;

    private final List<IconTab> tabs = new ArrayList<>();

    private IconTab currentTab;

    private EditBox searchField;

    /**
     * @param currentId the slot's current icon id, used to open on its tab and highlight it; may be null
     */
    public IconPickerScreen(Screen parent, String currentId, Consumer<String> onSelect) {
        super(Component.translatable("screen.radial.icon_picker.title"));
        this.parent = parent;

        Consumer<String> recordingSelect = id -> {
            IconHistory.recordUse(id);
            onSelect.accept(id);
        };

        // Register Tabs
        RecentIconTab recentTab = new RecentIconTab(currentId, recordingSelect, this::onClose);
        ItemIconTab itemTab = new ItemIconTab(currentId, recordingSelect, this::onClose);
        tabs.add(recentTab);
        tabs.add(itemTab);
        tabs.add(new InventoryIconTab(currentId, recordingSelect, this::onClose));
        tabs.add(new EffectIconTab(currentId, recordingSelect, this::onClose));
        tabs.add(new PhosphorIconTab(currentId, recordingSelect, this::onClose));
        tabs.add(new GlyphIconTab(currentId, recordingSelect, this::onClose));

        this.currentTab = getInitialTab(currentId, recentTab, itemTab);
    }

    private IconTab getInitialTab(String currentId, IconTab recentTab, IconTab itemTab) {
        boolean hasIcon = currentId != null && !currentId.isBlank() && !currentId.equals("minecraft:air");

        if (hasIcon) {
            for (IconTab tab : tabs) {
                if (tab.accepts(currentId)) {
                    return tab;
                }
            }
        }

        return RecentIconTab.hasEntries() ? recentTab : itemTab;
    }

    @Override
    protected void init() {
        clearWidgets();

        int tabWidth = Math.min(80, width / Math.max(1, tabs.size()));
        int xOffset = (width - tabWidth * tabs.size()) / 2;

        for (IconTab tab : tabs) {
            Button button = Button.builder(tab.getTitle(), btn -> setTab(tab))
                    .bounds(xOffset, 10, tabWidth, 20)
                    .build();

            button.active = (tab != currentTab);
            addRenderableWidget(button);

            xOffset += tabWidth;
        }

        int listWidth = Math.min(350, (int) (width * 0.9));
        searchField = new EditBox(
                font,
                width / 2 - listWidth / 2,
                35,
                listWidth,
                20,
                Component.translatable("screen.radial.editor.search"));
        searchField.setHint(Component.translatable("screen.radial.editor.search"));
        searchField.setResponder(query -> {
            if (currentTab != null) currentTab.updateSearch(query);
        });

        addRenderableWidget(searchField);
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), btn -> onClose())
                .bounds(width / 2 - 100, height - 28, 200, 20)
                .build());

        currentTab.setup(width, height, renderable -> addRenderableWidget((AbstractWidget) renderable), listener -> {
            if (!this.children().contains(listener)) {
                addWidget((AbstractWidget) listener);
            }
        });

        // The field is recreated on every init, so the query already starts empty; calling setValue here would
        // re-run the search and throw away the tab's scroll to the current icon
        //? if >=26.4 {
        searchField.setVisible(currentTab.showSearchBar());
        //?} else
        // searchField.visible = currentTab.showSearchBar();
        setInitialFocus(searchField);
    }

    private void setTab(IconTab tab) {
        this.currentTab = tab;
        this.rebuildWidgets(); // Triggers init() again to cleanly swap widgets
    }

    @Override
    public void extractRenderState(@NonNull GuiGraphicsExtractor graphics) {
        graphics.fillGradient(0, 0, width, height, 0xC0101010, 0xD0101010);

        // Let the tab render its background/custom UI
        currentTab.extractRenderState(graphics);

        super.extractRenderState(graphics);
    }

    @Override
    public boolean keyPressed(@NonNull KeyEvent event) {
        // Ctrl+Tab / Ctrl+Shift+Tab cycle through the tabs
        if (event.isCycleFocus() && event.hasControlDown()) {
            int step = event.hasShiftDown() ? -1 : 1;
            setTab(tabs.get(Math.floorMod(tabs.indexOf(currentTab) + step, tabs.size())));
            return true;
        }

        // The tab gets first pick so arrows and Enter drive the icon grid even while typing a search
        if (currentTab.keyPressed(event)) {
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(@NonNull MouseButtonEvent click, boolean doubled) {
        if (currentTab.mouseClicked(click.x(), click.y(), click.button())) {
            return true;
        }

        boolean handled = super.mouseClicked(click, doubled);

        // Right-clicking to favorite focuses the icon list; hand focus back so typing keeps searching
        if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT && searchField != null && currentTab.showSearchBar()) {
            setFocused(searchField);
        }

        return handled;
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
