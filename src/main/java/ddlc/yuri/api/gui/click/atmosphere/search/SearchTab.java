package ddlc.yuri.api.gui.click.atmosphere.search;

import ddlc.yuri.Yuri;
import ddlc.yuri.api.gui.click.atmosphere.CategoryTab;
import ddlc.yuri.api.gui.click.atmosphere.ColumnRow;
import ddlc.yuri.api.gui.click.atmosphere.ModuleEntry;
import ddlc.yuri.modules.Module;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * "Search" column: a query field, and below it every module whose name matches once at least
 * {@link #MIN_QUERY} characters are typed. Results are ordinary ModuleEntry rows, so they toggle,
 * expand settings and take binds exactly like they do in their own category.
 */
public class SearchTab
extends CategoryTab {
    public static final int MIN_QUERY = 2;
    private static final int MAX_RESULTS = 40;
    private final SearchField field = new SearchField();
    private final SearchHint noResults = new SearchHint("No modules found");
    private final Map<Module, ModuleEntry> entries = new HashMap<Module, ModuleEntry>();
    private String shownQuery = "";

    public SearchTab() {
        super(null);
        this.rows.add(this.field);
    }

    @Override
    public String getTitle() {
        return "Search";
    }

    @Override
    public void render(int mouseX, int mouseY, float screenHeight, float progress, float alpha) {
        this.refresh();
        super.render(mouseX, mouseY, screenHeight, progress, alpha);
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        if (this.field.isFocused() && !this.isRowHovered(mouseX, mouseY, this.field)) {
            this.field.setFocused(false);
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private void refresh() {
        String query = SearchTab.normalize(this.field.getValue());
        if (query.equals(this.shownQuery)) {
            return;
        }
        this.shownQuery = query;
        this.rows.clear();
        this.rows.add(this.field);
        if (query.length() >= MIN_QUERY) {
            List<Module> matches = SearchTab.search(query);
            if (matches.isEmpty()) {
                this.add(this.noResults);
            }
            for (Module module : matches) {
                ModuleEntry entry = this.entries.get(module);
                if (entry == null) {
                    entry = new SearchResultEntry(this, module);
                    this.entries.put(module, entry);
                }
                this.add(entry);
            }
        }
        this.closeMissingModule();
        for (ModuleEntry entry : this.entries.values()) {
            if (this.rows.contains(entry)) continue;
            entry.setOpen(false);
            entry.setListeningForKey(false);
        }
    }

    private void add(ColumnRow row) {
        if (this.getLayout() != null) {
            row.setLayout(this.getLayout());
        }
        this.rows.add(row);
    }

    // best matches first: whole name, then name prefix, then a word prefix, then anywhere; ties alphabetical
    static List<Module> search(String query) {
        List<Module> ranked = new ArrayList<Module>();
        Map<Module, Integer> scores = new HashMap<Module, Integer>();
        for (Module module : Yuri.INSTANCE.getModuleManager().getModules()) {
            int score = SearchTab.score(module.getLabel(), query);
            if (score < 0) continue;
            scores.put(module, score);
            ranked.add(module);
        }
        ranked.sort((a, b) -> {
            int byScore = Integer.compare(scores.get(a), scores.get(b));
            return byScore != 0 ? byScore : a.getLabel().compareToIgnoreCase(b.getLabel());
        });
        return ranked.size() > MAX_RESULTS ? ranked.subList(0, MAX_RESULTS) : ranked;
    }

    private static int score(String label, String query) {
        String name = SearchTab.normalize(label);
        if (name.equals(query)) {
            return 0;
        }
        if (name.startsWith(query)) {
            return 1;
        }
        for (String word : label.toLowerCase().split("[^a-z0-9]+")) {
            if (word.startsWith(query)) {
                return 2;
            }
        }
        return name.contains(query) ? 3 : -1;
    }

    // case- and space-insensitive, so "killaura", "kill aura" and "Kill Aura" are the same query
    private static String normalize(String text) {
        return text == null ? "" : text.toLowerCase().replaceAll("[\\s_\\-]", "");
    }
}
