# 用 BBCode 显示带格式的文字

[← 返回 README](../../README_zh.md#指南) · [English](../bbcode.md) | 中文

`RXBBCodeView` 把 BBCode（论坛和游戏社区常用的标记）显示成带格式的文字，用户可以选择和复制。适合论坛帖子、评论、聊天消息、更新说明等由用户或服务器写的内容。

```java
RXBBCodeView view = new RXBBCodeView("[b]Hello[/b], see [url=https://example.com]this page[/url].");
view.setOnLinkActivated(event -> getHostServices().showDocument(event.getHref()));
```

控件从不自己打开链接。它的高度等于内容高度，也没有背景，可以直接放进卡片或聊天气泡。内容很长时，把它放进 `ScrollPane` 并调用 `setFitToWidth(true)`；拖动选择超出边缘时，`ScrollPane` 会跟着滚动。

## 标签

| 用途 | 标签 |
|---|---|
| 格式 | `[b]` `[i]` `[u]` `[s]` `[sub]` `[sup]` |
| 颜色、标记、字号和字体 | `[color=red]` `[mark]` 或 `[mark=#ffe08a]` `[size=5]` 或 `[size=18px]` `[font=Georgia]` |
| 链接和图片 | `[url]…[/url]` `[url=…]文字[/url]` `[email]` `[img]…[/img]` `[img=320x200]…[/img]` `[img src=…][/img]` |
| 标题 | `[h1]` 到 `[h6]`，`[heading=2]` |
| 列表 | `[list]` `[list=1]` `[list=a]`，每一项用 `[*]` 开头；也可以用 `[ul]`、`[ol]` 加 `[li]` |
| 表格 | `[table]` `[tr]` `[th]` `[td]`，单元格可以写 `colspan=2` 和 `align=right` |
| 引用 | `[quote]` `[quote=Ada]` |
| 代码 | `[code]` `[code=java]`，一行之内用 `[icode]` |
| 点击后才显示 | `[spoiler=标题]` 是可以展开的块，`[ispoiler]` 用在一行文字里 |
| 段落 | `[p]`，或者直接空一行 |
| 对齐和间隔 | `[left]` `[center]` `[right]` `[justify]` `[indent]` `[indent=2]` `[hr]` |
| 自己的样式 | 句子里用 `[span=warning]`，单独一块用 `[div=note]`；只用于可信的文字，见[下文](#在文字里使用样式类和-css) |
| 不解析标签 | `[noparse]` 之间的内容按原文显示 |

`[size=…]` 写 1 到 7 时是论坛的七档字号，3 是正常大小；再大的数字，49 及以下是像素，50 及以上是百分比。

常见的其他写法也能用，比如 `[strong]`、`[highlight]`，完整列表见 `BBCodeParser` 的 Javadoc。一个换行就是换行，空一行就是新的段落。正文里以 `http://`、`https://` 或 `www.` 开头的网址会自动变成链接。

任何文字都不会让控件出错。不是有效 BBCode 的部分按原文显示，所以 `a[i] = b[0];` 还是原来的样子。`view.getDocument().warnings()` 会列出没看懂的地方，可以用在编辑器的预览里。

## 会变化的文字

`content` 可以随时设置，次数不限。只有变化的段落和块会重新创建，改动位置之前选中的文字也会继续选中。所以实时预览只要一行：

```java
preview.contentProperty().bind(editor.textProperty());
```

一段一段到达的回答也一样：

```java
view.setContent(view.getContent() + piece);
```

`[b]` 这样的标签，在闭标签到达之前按原文显示。如果觉得碍眼，可以等一对标签到齐了再追加。

## 应用自己的标签

代表一个地址的标签，一行就能加上。地址可以是任何内容，只要应用在点击时能看懂：

```java
view.setParser(BBCodeParser.builder()
        .linkTag("user", id -> "app:members/" + id)
        .linkTag("issue", number -> "app:issues/" + number)
        .build());
view.setOnLinkActivated(event -> open(event.getHref()));
view.setContent("[user=42]Ada[/user] closed [issue]17[/issue].");
```

想让这些链接和普通链接不一样，可以带上样式类：`linkTag("user", "user-link", id -> …)`，然后在样式表里写 `.user-link { -fx-fill: purple; }` 就行。

添加其他标签时，同时写上创建节点的工厂，可以返回任何 JavaFX 节点。`inlineTag` 放在一行文字里，`blockTag` 自成一块：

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

工厂收到的是陌生人写的文字，值可能没有写，也可能是乱写的。这时返回 `null`，不要抛异常，控件会改为显示标签之间的文字，这里就是表情的名字。用户复制到的也是这段文字；没有内容的标签（用 `Content.NONE` 添加，比如 `[progress=70]`）不会出现在复制的文字里。

`context.getContent()` 返回一个节点，里面是标签之间的内容，它的文字可以和其他文字一起选中。

控件可能会重新创建标签的节点，比如周围的文字变化时。所以像是否投过票这样的状态，要存在应用里，不要存在节点上。

`inlineTag` 的节点作为一个整体排版，不会换行，太宽时会超出控件的边界。它只适合短内容，超过一行的用 `blockTag`。只有直接返回 `Text` 时，文字才会和前后的内容一起换行。如果只是想让几个字换个样子，可以用 `[span]` 加样式类，它和普通文字一样换行；这要先[开启](#在文字里使用样式类和-css)，而且只能用于可信的文字。

`alias` 给标签加别名，`disable` 去掉标签。解析器创建后不会再变，整个应用的控件可以共用一个。解析器会一直保留工厂，所以共用的解析器里，工厂不要引用某个页面。节点需要用到所在页面的内容时，添加标签时不写工厂，改在那个控件的 `tagFactory` 里创建节点：

```java
view.setParser(sharedParser);   // 其中有 .inlineTag("vote", BBCodeParser.Content.NONE)
view.setTagFactory(context -> voteButton(context.getTag().value()));
```

## 在文字里使用样式类和 CSS

自己写的文字，比如公告、更新说明，可以使用应用里的样式。在解析器里开启，两个设置默认都是关闭的：

```java
BBCodeParser announcements = BBCodeParser.builder()
        .styleClasses(true)
        .inlineStyles(true)
        .build();
view.setParser(announcements);
```

```text
[span=warning]句子里的几个字[/span]
[span class="warning big"]两个样式类[/span]
[span style="-fx-fill: green"]直接写 CSS[/span]
[div=note]单独的一块，里面可以有[b]任何[/b]内容[/div]
[url=https://example.com class=more]链接[/url]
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
> 只对可信的文字开启，不要用于用户写的内容。有了样式类，文字可以做成应用里任何部分的样子。内联样式能做的更多：把文字移到窗口的其他位置，冒充提示或按钮；把文字藏起来；从任何地址加载图片，解析器禁止图片时也一样。这些内容不做任何检查。

可信的文字单独用一个解析器，显示其他人内容的解析器保持关闭。关闭时只忽略 `class` 和 `style`，文字和其他格式都照常显示，`warnings()` 里会有一条 `STYLE_NOT_ALLOWED`。

- 优先用样式类：颜色可以跟着主题变，内联样式里写死的颜色不会变。
- 句子里文字的颜色是 `-fx-fill`。在 `[div]` 块里，重新定义 `-rx-on-surface` 改文字颜色，`-rx-on-surface-secondary` 改列表标记，`-rx-bbcode-link-color` 改链接。
- 格式标签优先于样式：`[color=red][span=warning]文字[/span][/color]` 显示为红色。

## 来自陌生人的文字

链接只能指向 `http`、`https` 和 `mailto` 地址，图片只能来自 `http` 和 `https`，可以用 `linkSchemes` 和 `imageSchemes` 修改。标签里的值不会当作 CSS 使用（除非[主动开启](#在文字里使用样式类和-css)），字号也有上下限。图片的高度默认不限，可以用 `maxImageHeight` 限制。

控件会加载文字里的图片，图片所在的服务器因此会知道用户的网络地址。想从缓存加载，或者通过自己的服务器中转，可以设置 `imageFactory`。完全不想显示图片时，创建解析器时写上 `disable("img")`。

## 外观

颜色跟随主题。想给文字换颜色，在控件上重新定义这些颜色：

```css
.article {
    -rx-on-surface: #3b4252;
    -rx-bbcode-link-color: #b4543a;
    -rx-paragraph-spacing: 12px;
    -fx-font-size: 15px;
}
```

引用、代码、表格和其他部分的样式类，见 [CSS 参考页](../../rxcontrols-samples/src/main/resources/html/css-reference.html)。

粗体和斜体需要字体本身带有这些字形。在较新的 macOS 上，JavaFX 用系统字体画不出粗体和斜体；很多中日韩字体也没有斜体。需要时换一个字形齐全的字体，例如 `-fx-font-family: "Arial";`。Arial 里没有中日韩文字，这些字能不能显示成粗体，取决于系统里的字体，请在每个要支持的系统上实际看一下。

[演示程序](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXBBCodeViewDemo.java)是一个论坛主题，带回复预览；[交互示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/showcase/RXBBCodeViewShowcase.java)可以编辑文字，每个属性都有开关。这个控件只负责显示；需要编辑时，用 `TextArea` 加上预览。不支持视频。
