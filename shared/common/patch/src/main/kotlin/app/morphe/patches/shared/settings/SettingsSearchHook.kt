// Modified by lavin33, 2026-12-04

package app.morphe.patches.shared.settings

import app.morphe.extension.shared.settings.bindings.RvxSettingsUi
import app.morphe.extension.shared.settings.bindings.SettingsSearchNavigation
import app.morphe.extension.shared.settings.bindings.SettingsSearchUi
import app.morphe.extension.youtube.settings.bindings.YouTubeSettingsSearchFallback
import app.reseam.patch.ExtClass
import app.reseam.patch.addMethod
import app.reseam.patch.after
import app.reseam.patch.before
import app.reseam.patch.dex.AccessFlags
import app.reseam.patch.dex.Opcode
import app.reseam.patch.dex.jumps
import app.reseam.patch.field
import app.reseam.patch.klass
import app.reseam.patch.method
import app.reseam.patch.point
import app.reseam.patch.points
import app.reseam.patch.reserveLocal
import app.reseam.patch.types.NewField

private const val OPEN_PAGE_CALLBACK = "Lapp/reseam/runtime/kotlin/jvm/functions/Function1;"
private const val SETTINGS_SESSION = "Lapp/reseam/runtime/SettingsSession;"
private const val SHOWN_PAGE = $$"Lapp/reseam/runtime/SettingsSession$Shown;"
private const val BUILT_PAGE = "Lapp/reseam/runtime/BuiltPage;"
private const val SCROLL_VIEW = "Landroid/widget/ScrollView;"
private const val SEARCH_BAR = "Lapp/reseam/runtime/ui/SearchBar;"
private const val EDITOR_ACTION = $$"Landroid/widget/TextView$OnEditorActionListener;"

private object SearchResults : ExtClass("app.reseam.runtime.SearchResults") {
    val view by field("Landroid/widget/LinearLayout;")
    val bundle by field("Lapp/reseam/runtime/ReseamBundle;")
    val rows by field("Lapp/reseam/runtime/SettingRows;")
    val page by field("Landroid/view/View;")
    val empty by field("Landroid/widget/TextView;")
    val show by method("Ljava/lang/String;")
}

/** RVX settings search on every page; YouTube also gets the Gemini fallback for queries without a local match. */
internal fun installSettingsSearch(music: Boolean) {
    val navigation = klass(SEARCH_BAR)
    val opener = "patch_openSettingsPage"
    navigation.classDef.addField(NewField(opener, OPEN_PAGE_CALLBACK, AccessFlags.PUBLIC.toUInt()))
    val callback = navigation.field(opener)

    navigation.method("<init>").point {
        invokeVirtual { name("setOnEditorActionListener"); params(EDITOR_ACTION) }
    }.captureArgumentAs("editorAction", 1, EDITOR_ACTION).before {
        capture("editorAction").assign(SettingsSearchUi.chainEditorAction(capture("editorAction")))
    }

    // Adapt the runtime's relocated Kotlin callback to the extension's interface. Pages open like a page link:
    // unscrolled, with no query and nothing for the runtime to reveal.
    navigation.classDef.addInterface(SettingsSearchUi.Navigator.descriptor)
    navigation.addMethod("patch_openPage", "(Ljava/lang/String;)V") {
        val page = newInstance(
            OPEN_PAGE, "(Ljava/lang/String;ILjava/lang/String;Ljava/lang/String;)V",
            param(0), int(0), string(""), nullObject,
        )
        val invoke = "(Ljava/lang/Object;)Ljava/lang/Object;"
        thisObject.field(callback).callInterface(OPEN_PAGE_CALLBACK, "invoke", invoke, page)
        returnVoid()
    }

    val page = SettingsScreen.settingsPage.target
    showSearchOnEveryPage()
    val open = page.reserveLocal("rvxSearchOpen", OPEN_PAGE_CALLBACK)
    page.before { local(open).assign(param(4)) }
    page.point {
        invokeVirtual { owner(SEARCH_BAR); name("onQueryChange") }
    }.captureArgumentAs("search", 0, SEARCH_BAR).after {
        val search = capture("search")
        search.set(callback, local(open))
        SettingsSearchUi.install(search, param(0), param(1), param(2))
        if (!music) YouTubeSettingsSearchFallback.install()
    }
    page.after {
        val scroll = result.callVirtual(BUILT_PAGE, "getScroll", "()$SCROLL_VIEW")
        val pageId = param(2).openPageId()
        SettingsSearchNavigation.reveal(scroll, param(0), pageId)
        RvxSettingsUi.enablePatchInfoSectionCopy(scroll, pageId)
    }

    val session = klass(SETTINGS_SESSION)
    session.method("display").before { SettingsSearchNavigation.track(thisObject) }
    val shown = session.field("shown")
    session.addMethod("patch_leaveSearch", "()Z") {
        val current = thisObject.field(shown)
        whenNotNull(current) {
            val built = current.callVirtual(SHOWN_PAGE, "getPage", "()$BUILT_PAGE")
            returnValue(SettingsSearchUi.leaveSearch(built.callVirtual(BUILT_PAGE, "getScroll", "()$SCROLL_VIEW")))
        }
        returnValue(bool(false))
    }
    klass("app.reseam.runtime.SettingsPanel").method("back").point {
        invokeVirtual { owner($$"app.reseam.runtime.PanelState$Visible"); name("getSession") }
    }.next { resultOf() }.captureAs("session", SETTINGS_SESSION).after {
        whenTrue(capture("session").callVirtual(SETTINGS_SESSION, "patch_leaveSearch", "()Z")) { returnVoid() }
    }

    // Results use the same SettingRows as their page. Do not replace click/change listeners of editable rows:
    // Reseam invokes onChange after storing, including for edits made from search.
    klass("app.reseam.runtime.SettingRows").method("create").after {
        val key = param(0).callVirtual("app.reseam.runtime.SchemaSetting", "getKey", "()Ljava/lang/String;")
        SettingsSearchUi.tagRow(result, key)
        RvxSettingsUi.enablePatchInfoCopy(result, key)
    }
    klass("app.reseam.runtime.SearchResults").method("<init>").after {
        SettingsSearchUi.prepareResults(thisObject.field(SearchResults.view))
    }
    SearchResults.show.target.before {
        val shown = SettingsSearchUi.showResults(
            thisObject.field(SearchResults.view), thisObject.field(SearchResults.page),
            thisObject.field(SearchResults.rows), thisObject.field(SearchResults.empty),
            thisObject.field(SearchResults.bundle), param(0),
        )
        whenTrue(shown) { returnVoid() }
    }
}

/** Reseam builds the search bar and its results on the root page only; RVX pages all get them. */
private fun showSearchOnEveryPage() {
    val page = SettingsScreen.settingsPage.target
    val searchBar = page.point {
        invokeVirtual { owner("app.reseam.runtime.ui.Ui"); name("searchBar") }
    }
    val guard = searchBar.previous { opcode(Opcode.IF_EQZ) }
    val skipIndex = checkNotNull(page.method.jumps(guard.index)?.branch)
    check(skipIndex > searchBar.index) { "Not the root guard of the settings search bar" }
    val skip = page.points { where { true } }.all.single { it.index == skipIndex }
    val show = guard.next { where { true } }
    guard.before {
        whenFalse(SettingsSearchUi.showsSearch(param(0), param(2).openPageId())) { jumpTo(skip) }
        jumpTo(show)
    }
}
