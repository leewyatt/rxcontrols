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

其他标签先加到解析器里，再由 `tagFactory` 创建节点。`inlineTag` 放在一行文字里，`blockTag` 自成一块：

```java
view.setParser(BBCodeParser.builder()
        .inlineTag("emoji", BBCodeParser.Content.TEXT)
        .blockTag("note", BBCodeParser.Content.MARKUP)
        .build());
view.setTagFactory(context -> switch (context.getTag().name()) {
    case "emoji" -> {
        Image image = emojis.get(context.getTag().text());
        yield image == null ? null : new ImageView(image);
    }
    case "note" -> new NoteCard(context.getContent());
    default -> null;
});
view.setContent("Nice! [emoji]tada[/emoji]\n[note]Saved in [b]Drafts[/b].[/note]");
```

工厂收到的是陌生人写的文字，要考虑名字不存在的情况。返回 `null` 时，控件显示标签之间的文字，这里就是表情的名字。用户复制到的也是这段文字；没有内容的标签（用 `Content.NONE` 添加，比如 `[progress=70]`）不会出现在复制的文字里。

`context.getContent()` 返回一个节点，里面是标签之间的内容，它的文字可以和其他文字一起选中。`alias` 给标签加别名，`disable` 去掉标签。解析器创建后不会再变，整个应用的控件可以共用一个。

## 来自陌生人的文字

链接只能指向 `http`、`https` 和 `mailto` 地址，图片只能来自 `http` 和 `https`，可以用 `linkSchemes` 和 `imageSchemes` 修改。标签里的值从不当作 CSS 使用，字号也有上下限。图片的高度默认不限，可以用 `maxImageHeight` 限制。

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
