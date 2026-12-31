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
| Links and images | `[url]…[/url]` `[url=…]text[/url]` `[email]` `[img]…[/img]` `[img=320x200]…[/img]` `[img src=…][/img]` |
| Headings | `[h1]` to `[h6]`, `[heading=2]` |
| Lists | `[list]` `[list=1]` `[list=a]` with `[*]` for each item, or `[ul]` and `[ol]` with `[li]` |
| Tables | `[table]` `[tr]` `[th]` `[td]`, with `colspan=2` and `align=right` on a cell |
| Quotes | `[quote]` `[quote=Ada]` |
| Code | `[code]` `[code=java]`, and `[icode]` within a line |
| Hidden until clicked | `[spoiler=Title]` for a block that opens, `[ispoiler]` for words within a line |
| Paragraphs | `[p]`, or just an empty line |
| Alignment and distance | `[left]` `[center]` `[right]` `[justify]` `[indent]` `[indent=2]` `[hr]` |
| Your own look | `[span=warning]` in a line, `[div=note]` as a block; only for text that you trust, see [below](#style-classes-and-css-in-the-text) |
| No tags | `[noparse]` shows what is between as it is written |

A size from 1 to 7 is one of the seven sizes of forums, 3 being the normal one. Larger numbers are pixels up to 49 and percent from 50.

Common other spellings, like `[strong]` or `[highlight]`, work too; the Javadoc of `BBCodeParser` lists them. A line feed starts a new line and an empty line a new paragraph. Addresses in the text that begin with `http://`, `https://` or `www.` become links without a tag.

No text can make the view fail. What is not valid BBCode is shown as it was written, so `a[i] = b[0];` stays what it is. `view.getDocument().warnings()` lists what was not understood, for example for the preview of an editor.

## Text that changes

Set `content` as often as you like. Only the paragraphs and blocks that differ are created again, and what is selected in front of the change stays selected. That is enough for a live preview:

```java
preview.contentProperty().bind(editor.textProperty());
```

and for an answer that arrives in pieces:

```java
view.setContent(view.getContent() + piece);
```

A tag like `[b]` is shown as it is written until its closing tag arrives. If that disturbs, hold back what follows an open tag until it is complete.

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

To tell these links apart from others, give them a style class: `linkTag("user", "user-link", id -> …)`. In your style sheet, `.user-link { -fx-fill: purple; }` is then enough.

For everything else, add the tag together with a factory for its node, which can be any JavaFX node. `inlineTag` stands in a line, `blockTag` is a block of its own:

```java
view.setParser(BBCodeParser.builder()
        .inlineTag("emoji", BBCodeParser.Content.TEXT, context -> {
            Image image = emojis.get(context.getTag().text());
            return image == null ? null : new ImageView(image);
        })
        .blockTag("note", BBCodeParser.Content.MARKUP, context -> new NoteCard(context.getContent()))
        .build());
view.setContent("Nice! [emoji]tada[/emoji]\n[note]Saved in [b]Drafts[/b].[/note]");
```

The factory gets the text of strangers: a value can be missing or make no sense. Return `null` then, and do not throw an exception. The view shows what is between the tags instead, here the name of the emoji. That text is also what users copy; a tag without content, like `[progress=70]` with `Content.NONE`, leaves nothing in copied text.

`context.getContent()` is a node with what is between the tags. Users can select its text together with the rest.

The view can create the node of a tag again, for example when the text around it changes. So keep state, like whether somebody has voted, in the application and not in the node.

The node of an `inlineTag` is laid out as a whole: it does not wrap, and sticks out of the view if it is too wide. Keep it short, and use `blockTag` for more than a line. Only a `Text` wraps together with the words around it. If a few words only need another look, `[span]` with a style class wraps like the rest of the text. It has to be [turned on](#style-classes-and-css-in-the-text), and is only for text that you trust.

`alias` adds another name for a tag, and `disable` removes tags. A parser never changes, so one can serve all views of an application. It keeps its factories, so in such a parser they should not refer to a page. If a node needs something of its page, add the tag without a factory and create the node in the `tagFactory` of the view:

```java
view.setParser(sharedParser);   // with .inlineTag("vote", BBCodeParser.Content.NONE)
view.setTagFactory(context -> voteButton(context.getTag().value()));
```

## Style classes and CSS in the text

Text that you write yourself, like announcements or release notes, can use the styles of your application. Turn that on in the parser; both settings are off by default:

```java
BBCodeParser announcements = BBCodeParser.builder()
        .styleClasses(true)
        .inlineStyles(true)
        .build();
view.setParser(announcements);
```

```text
[span=warning]Words in a sentence[/span]
[span class="warning big"]Two classes[/span]
[span style="-fx-fill: green"]CSS in the text[/span]
[div=note]A block with [b]any[/b] content[/div]
[url=https://example.com class=more]A link[/url]
```

```css
.warning {
    -fx-fill: #b91c1c;
    -fx-font-weight: bold;
}

.note {
    -fx-background-color: #ecfdf5;
    -fx-padding: 8px 12px;
    -rx-on-surface: #065f46;
}
```

> [!WARNING]
> Only turn these on for text that you trust, never for text of users. With a style class, a text can look like any part of your application. An inline style can do even more: move text over other parts of the window to imitate a message or a button, hide it, and load images from any address, also when the parser allows none. Nothing in it is checked.

Use a parser of its own for trusted text, and leave the settings off in the one for everybody else. There, `class` and `style` are left out: the text and all other formatting stay, and `warnings()` reports it as `STYLE_NOT_ALLOWED`.

- Prefer style classes. Their colors can change together with the theme, those of an inline style stay as they are.
- The color of words is `-fx-fill`. In a block, redefine `-rx-on-surface` for the text, `-rx-on-surface-secondary` for the markers of lists and `-rx-bbcode-link-color` for links.
- Formatting tags go before a style: in `[color=red][span=warning]text[/span][/color]` the text is red.

## Text from strangers

Links only lead to `http`, `https` and `mailto` addresses, and images only come from `http` and `https`; `linkSchemes` and `imageSchemes` change that. Values of tags are never used as CSS, unless you [allow it](#style-classes-and-css-in-the-text), and font sizes stay within limits. An image can be as high as it likes; set `maxImageHeight` to limit that.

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

Bold and italic text needs a font that has these faces. JavaFX does not draw them with the system font of recent versions of macOS, and many Chinese, Japanese and Korean fonts have no italics. If they matter, set a font that has them, for example `-fx-font-family: "Arial";`. Arial has no Chinese, Japanese or Korean characters; whether those can be bold depends on the fonts of the system, so look at the result on each system that you support.

The [demo](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXBBCodeViewDemo.java) is a forum topic with a preview of the reply, and the [showcase](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXBBCodeViewShowcase.java) has a text to edit and a switch for each property. The view only shows text; to edit it, use a `TextArea` next to a preview. Videos are not supported.
