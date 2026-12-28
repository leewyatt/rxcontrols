# Formatted text from BBCode

[← Back to README](../README.md#guides) · English | [中文](zh/bbcode.md)

`RXBBCodeView` shows text with BBCode, the markup of forums and game communities, as formatted text that the user can select and copy. Use it for forum posts, comments, chat messages, release notes and other text that people or a server write.

```java
RXBBCodeView view = new RXBBCodeView("[b]Hello[/b], see [url=https://example.com]this page[/url].");
view.setOnLinkActivated(event -> getHostServices().showDocument(event.getHref()));
```

The view never opens a link on its own. It is as high as its content and has no background, so it fits into a card or a chat bubble as it is. For a long text, put it into a `ScrollPane` with `setFitToWidth(true)`; the pane scrolls along when the user drags a selection past its edge.

## Tags

| Purpose | Tags |
|---|---|
| Format | `[b]` `[i]` `[u]` `[s]` `[sub]` `[sup]` |
| Color, marker, size and font | `[color=red]` `[mark]` or `[mark=#ffe08a]` `[size=5]` or `[size=18px]` `[font=Georgia]` |
| Links and images | `[url]…[/url]` `[url=…]text[/url]` `[email]` `[img]…[/img]` `[img=320x200]…[/img]` |
| Headings | `[h1]` to `[h6]`, `[heading=2]` |
| Lists | `[list]` `[list=1]` `[list=a]` with `[*]` for each item, or `[ul]` and `[ol]` with `[li]` |
| Tables | `[table]` `[tr]` `[th]` `[td]`, with `colspan=2` and `align=right` on a cell |
| Quotes | `[quote]` `[quote=Ada]` |
| Code | `[code]` `[code=java]`, and `[icode]` within a line |
| Hidden until clicked | `[spoiler=Title]` for a block that opens, `[ispoiler]` for words within a line |
| Alignment and distance | `[left]` `[center]` `[right]` `[justify]` `[indent]` `[hr]` |
| No tags | `[noparse]` shows what is between as it is written |

Common other spellings, like `[strong]` or `[highlight]`, work too; the Javadoc of `BBCodeParser` lists them. A line feed starts a new line and an empty line a new paragraph. Addresses in the text that begin with `http://`, `https://` or `www.` become links without a tag.

No text can make the view fail. What is not valid BBCode is shown as it was written, so `a[i] = b[0];` stays what it is. `view.getDocument().warnings()` lists what was not understood, for example for the preview of an editor.

## Text that changes

Set `content` as often as you like. Only the paragraphs and blocks that differ are created again, and a selection in the others stays. That is enough for a live preview:

```java
preview.contentProperty().bind(editor.textProperty());
```

and for an answer that arrives in pieces:

```java
view.setContent(view.getContent() + piece);
```

## Tags of the application

A tag that stands for an address needs one line. The address can be anything that the application understands when the link is clicked:

```java
view.setParser(BBCodeParser.builder()
        .linkTag("user", id -> "app:members/" + id)
        .linkTag("issue", number -> "app:issues/" + number)
        .build());
view.setOnLinkActivated(event -> open(event.getHref()));
view.setContent("[user=42]Ada[/user] closed [issue]17[/issue].");
```

For everything else, add the tag to the parser and create its node in the `tagFactory`. `inlineTag` stands in a line, `blockTag` is a block of its own:

```java
view.setParser(BBCodeParser.builder()
        .inlineTag("emoji", BBCodeParser.Content.NONE)
        .blockTag("note", BBCodeParser.Content.MARKUP)
        .build());
view.setTagFactory(context -> switch (context.getTag().name()) {
    case "emoji" -> new ImageView(emojis.get(context.getTag().value()));
    case "note" -> new NoteCard(context.getContent());
    default -> null;
});
view.setContent("Nice! [emoji=tada]\n[note]Saved in [b]Drafts[/b].[/note]");
```

`context.getContent()` is a node with what is between the tags. Users can select its text together with the rest. `alias` adds another name for a tag, and `disable` removes tags. A parser never changes, so one can serve all views of an application.

## Text from strangers

Links only lead to `http`, `https` and `mailto` addresses, and images only come from `http` and `https`; `linkSchemes` and `imageSchemes` change that. Values of tags are never used as CSS, and sizes stay within limits.

The view does load the images of the text, which tells their server the address of the user. To load them from a cache or through your own server, set an `imageFactory`. To show no images at all, build the parser with `disable("img")`.

## Look

The colors come from the theme. To give the text another color, redefine the colors on the view:

```css
.article {
    -rx-on-surface: #3b4252;
    -rx-bbcode-link-color: #b4543a;
    -rx-paragraph-spacing: 12px;
    -fx-font-size: 15px;
}
```

The [CSS reference](../rxcontrols-samples/src/main/resources/html/css-reference.html) lists the style classes of quotes, code, tables and all other parts.

Bold and italic text needs a font that has these faces. JavaFX does not draw them with the system font of recent versions of macOS, and many Chinese, Japanese and Korean fonts have no italics. If they matter, set a font that has them, for example `-fx-font-family: "Arial";`.

The [demo](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXBBCodeViewDemo.java) is a forum topic with a preview of the reply, and the [showcase](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXBBCodeViewShowcase.java) has a text to edit and a switch for each property. The view only shows text; to edit it, use a `TextArea` next to a preview. Videos are not supported.
