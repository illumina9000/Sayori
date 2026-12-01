package ddlc.yuri.api.gui.click.atmosphere.search;

import ddlc.yuri.api.gui.click.atmosphere.CategoryTab;
import ddlc.yuri.api.gui.click.atmosphere.ModuleEntry;
import ddlc.yuri.modules.Module;

/** A module row in the Search column; its tooltip also names the module's category. */
public class SearchResultEntry
extends ModuleEntry {
    public SearchResultEntry(CategoryTab tab, Module module) {
        super(tab, module);
    }

    @Override
    public String description() {
        String category = this.getModule().getCategory().getName();
        String description = super.description();
        return description == null ? category : category + ": " + description;
    }
}
