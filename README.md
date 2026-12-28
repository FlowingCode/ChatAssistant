[![Published on Vaadin Directory](https://img.shields.io/badge/Vaadin%20Directory-published-00b4f0.svg)](https://vaadin.com/directory/component/chat-assistant-add-on)
[![Stars on vaadin.com/directory](https://img.shields.io/vaadin-directory/star/chat-assistant-add-on.svg)](https://vaadin.com/directory/component/chat-assistant-add-on)
[![Build Status](https://github.com/FlowingCode/ChatAssistant/actions/workflows/maven.yml/badge.svg)](https://github.com/FlowingCode/ChatAssistant/actions/workflows/maven.yml)
[![Maven Central](https://img.shields.io/maven-central/v/org.vaadin.addons.flowingcode/chat-assistant-addon)](https://mvnrepository.com/artifact/org.vaadin.addons.flowingcode/chat-assistant-addon)
[![Javadoc](https://img.shields.io/badge/javadoc-00b4f0)](https://javadoc.flowingcode.com/artifact/org.vaadin.addons.flowingcode/chat-assistant-addon)

# Chat Assistant Add-on

A Vaadin Flow component for conversations: with an assistant, with a support team, or between the
people of an application. It opens from a floating action button (FAB) into a resizable window,
and can also be maximized over the page or laid out inline, inside a view of the application.

The component handles the conversation's presentation and behavior; what is said in it, and who
says it, remains under the application's control. Messages can be any subclass of `Message`,
rendered with the default layout or with a renderer of your own.

<p align="center">
  <img src="docs/chat-assistant.png" width="880"
    alt="The chat window with its default look and with a customized one, and the FAB showing a reply next to it">
</p>

## Features

**Conversation**

* Messages sent programmatically, and a listener for those the user writes.
* Markdown content, answers streamed into a message as they are generated, and lazy loading of
  long histories through a `DataProvider`.
* Custom message renderers, header, footer and body, so the window can follow the application's
  own design.

**Floating button**

* Icon, size and color variants, any corner of the viewport or of a container, and a position the
  user can drag and the browser can remember.
* A short message next to the button, such as a greeting or the preview of a reply, with its
  sender, its time and an action of its own.
* A menu of actions offered in place of opening the window directly.
* An unread count on the button, optionally repeated in the page's title for other tabs.

**Window**

* Resizable from its edges and corners, within bounds, with optional resize indicators and a size
  the browser can remember across visits.
* Maximized over the whole page, or presented inline where the view lays it out.
* Another component shown in place of the conversation or of its messages, such as a home page.
* A keyboard shortcut that opens and closes it from anywhere on the page.
* Desktop and mobile modes, switched automatically at a breakpoint, with listeners for the mode
  and for the window's own width.

Everything can be configured through `ChatAssistant.builder()` or changed later with its setters.

## Supported versions

Supported versions: Vaadin 24-25 (add-on version 5.x)

## Online demo

[Online demo here](http://addonsv25.flowingcode.com/chat-assistant)

## Download release

[Available in Vaadin Directory](https://vaadin.com/directory/component/chat-assistant-add-on)

### Maven install

Add the following dependencies in your pom.xml file:

```xml
<dependency>
   <groupId>org.vaadin.addons.flowingcode</groupId>
   <artifactId>chat-assistant-addon</artifactId>
   <version>X.Y.Z</version>
</dependency>
```
<!-- the above dependency should be updated with latest released version information -->

Release versions since 5.0.1 are available from Maven Central repository. Earlier versions are available from the Vaadin add-on repository. SNAPSHOT versions are published to [GitHub Packages](https://github.com/FlowingCode/ChatAssistant/packages) (`https://maven.pkg.github.com/FlowingCode/ChatAssistant`), which requires authenticating with a GitHub token that has the `read:packages` scope.

## Building and running demo

- git clone repository
- mvn clean install jetty:run

To see the demo, navigate to http://localhost:8080/

## Release notes

See [here](https://github.com/FlowingCode/ChatAssistant/releases)

## Issue tracking

The issues for this add-on are tracked on its github.com page. All bug reports and feature requests are appreciated. 

## Contributions

Contributions are welcome. There are two primary ways you can contribute: by reporting issues or by submitting code changes through pull requests. To ensure a smooth and effective process for everyone, please follow the guidelines below for the type of contribution you are making.

#### 1. Reporting Bugs and Requesting Features

Creating an issue is a highly valuable contribution. If you've found a bug or have an idea for a new feature, this is the place to start.

* Before creating an issue, please check the existing issues to see if your topic is already being discussed.
* If not, create a new issue, choosing the right option: "Bug Report" or "Feature Request". Try to keep the scope minimal but as detailed as possible.

> **A Note on Bug Reports**
> 
> Please complete all the requested fields to the best of your ability. Each piece of information, like the environment versions and a clear description, helps us understand the context of the issue.
> 
> While all details are important, the **[minimal, reproducible example](https://stackoverflow.com/help/minimal-reproducible-example)** is the most critical part of your report. It's essential because it removes ambiguity and allows our team to observe the problem firsthand, exactly as you are experiencing it.

#### 2. Contributing Code via Pull Requests

As a first step, please refer to our [Development Conventions](https://github.com/FlowingCode/DevelopmentConventions) page to find information about Conventional Commits & Code Style requirements.

Then, follow these steps for creating a contribution:
 
- Fork this project.
- Create an issue to this project about the contribution (bug or feature) if there is no such issue about it already. Try to keep the scope minimal.
- Develop and test the fix or functionality carefully. Only include minimum amount of code needed to fix the issue.
- For commit message, use [Conventional Commits](https://github.com/FlowingCode/DevelopmentConventions/blob/main/conventional-commits.md) to describe your change.
- Send a pull request for the original project.
- Comment on the original issue that you have implemented a fix for it.

## License & Author

This add-on is distributed under Apache License 2.0. For license terms, see LICENSE.txt.

Chat Assistant Add-on is written by Flowing Code S.A.

# Developer Guide

## Getting started

`ChatAssistant<T extends Message>` adds a floating action button (FAB) to the page that opens the
chat window. Messages are sent to it programmatically, and the user's input arrives through a
submit listener:

```java
ChatAssistant<Message> chatAssistant = new ChatAssistant<>();
add(chatAssistant);

chatAssistant.sendMessage(Message.builder()
    .name("Assistant")
    .content("Hello, how can I help you?")
    .messageTime(LocalDateTime.now())
    .build());

chatAssistant.setSubmitListener(ev ->
    chatAssistant.sendMessage(Message.builder()
        .name("User")
        .content(ev.getValue())
        .messageTime(LocalDateTime.now())
        .build()));

chatAssistant.setOpened(true);
```

### Configuring with the builder

The builder sets up the button and the window in one place; each of its options also has a setter
for changes at runtime:

```java
ChatAssistant<Message> chatAssistant = ChatAssistant.<Message>builder()
    .fabIcon(new SvgIcon("icons/assistant.svg"))
    .defaultFabPosition(FabPosition.BOTTOM_LEFT)
    .fabMovable(true)
    .resizable(true)
    .markdownEnabled(true)
    .width("400px")
    .height("520px")
    .build();
```

## The conversation

### Streaming an answer

A message can be sent while its answer is still being produced, showing a loading indicator, and
then updated as the content arrives. Updates from another thread go through `UI.access`:

```java
Message answer = Message.builder().name("Assistant").loading(true).build();
chatAssistant.sendMessage(answer);

ui.access(() -> answer.setLoading(false));
// for each chunk received
ui.access(() -> {
  answer.setContent(answer.getContent() + chunk);
  chatAssistant.updateMessage(answer);
});
```

`setWhoIsTyping("Ana is typing…")` shows who is writing, until `clearWhoIsTyping()`.

### Long histories

With a `DataProvider`, the window requests messages page by page as the user scrolls, instead of
holding the whole conversation:

```java
chatAssistant.setDataProvider(DataProvider.fromCallbacks(
    query -> repository.findPage(query.getOffset(), query.getLimit()),
    query -> repository.count()));
```

### Rendering messages

Messages are rendered with Vaadin's message layout, or with Markdown when it is enabled. A renderer
of your own takes over completely, for instance to show bubbles, attachments or a subclass's extra
fields:

```java
chatAssistant.setMessagesRenderer(new ComponentRenderer<>(message -> new MessageBubble(message)));
```

### Header, footer and body

The header and the footer can be replaced, and the area between them, or the whole window, can show
another component for a while. Hidden, the conversation keeps its state:

```java
chatAssistant.setHeaderComponent(titleBar);
chatAssistant.setFooterComponent(composer);

chatAssistant.setBodyComponent(details);  // in place of the messages
chatAssistant.setBodyComponent(null);     // the messages again

chatAssistant.setWindowContent(home);     // in place of the whole conversation
chatAssistant.setWindowContent(null);
```

## The floating button

### Position, size and color

```java
chatAssistant.setFabPosition(FabPosition.TOP_RIGHT);
chatAssistant.addFabThemeVariants(FabVariant.LARGE);          // or SMALL
chatAssistant.addFabThemeVariants(FabVariant.LUMO_CONTRAST);  // or SUCCESS, ERROR
```

By default the button is fixed to the viewport. Placed in a container instead, it stays within it
and cannot be dragged:

```java
ChatAssistant<Message> chatAssistant = ChatAssistant.<Message>builder()
    .fabAnchoredToViewport(false)
    .build();
```

A button the user drags can keep its place across page loads, within the given time:

```java
chatAssistant.setFabPositionMemory(Duration.ofHours(8));
```

### A message next to the button

A short message can appear next to the button while the window is closed, such as a greeting or
the preview of a reply. It goes away after its duration, when dismissed, or when the window opens:

```java
chatAssistant.showFabMessage("Need help with this page?", Duration.ofSeconds(8));

chatAssistant.showFabMessage(FabMessage.builder()
    .text("Your order ships today.")
    .avatar(new Avatar("Ana Pérez"))
    .senderName("Ana Pérez")
    .timeLabel("now")
    .onClick(() -> openConversationWith("Ana Pérez"))
    .build());

chatAssistant.addFabMessageClosedListener(ev -> log(ev.getReason())); // TIMEOUT, DISMISSED, ...
```

### A menu of actions

With actions, the button opens a menu instead of the window. An action without a click handler
opens the window:

<p align="center">
  <img src="docs/fab-menu.png" width="320" alt="The FAB with a menu of four actions above it">
</p>

```java
chatAssistant.setFabActions(List.of(
    FabAction.builder()
        .text("Ask the assistant")
        .description("An answer right away")
        .icon(VaadinIcon.MAGIC.create())
        .build(),
    FabAction.builder()
        .text("Talk to support")
        .description("Usually replies within an hour")
        .icon(new Avatar("Ana Pérez"))
        .onClick(this::openSupport)
        .build()));
```

### Unread messages

The button's badge shows the given count. The page's title can show it too, as in "(3) Inbox", so
that it is visible from other tabs:

```java
chatAssistant.setUnreadMessages(3);
chatAssistant.setUnreadCountInTitle(true);
chatAssistant.setUnreadBadgeColors("var(--lumo-error-color)", "white");
```

## The window

### Size

```java
chatAssistant.setWindowWidth("400px");
chatAssistant.setWindowHeight("520px");
chatAssistant.setWindowMinWidth(300);   // honored on opening and while resizing
chatAssistant.setWindowMaxWidth(700);
```

The size the user gives the window can be kept across visits, in the browser's local storage:

```java
chatAssistant.setWindowSizeMemory(Duration.ofDays(30));
```

Assistants on the same origin share a remembered position or size unless they have different ids.

### Maximized

The window can cover the whole page and return to its previous size; Escape returns it as well:

```java
chatAssistant.setMaximized(true);
chatAssistant.addMaximizedChangedListener(ev -> maximizeButton.setVisible(!ev.isMaximized()));
```

### Inline

Instead of floating over the page, the conversation can be laid out by the view, for instance in a
side panel. The button is not shown; the view opens and closes the conversation, and is told when
the user closes it:

```java
chatAssistant.setPresentation(ChatPresentation.INLINE);
chatAssistant.setSizeFull();
sidePanel.add(chatAssistant);

helpButton.addClickListener(ev -> chatAssistant.setOpened(!chatAssistant.isOpened()));
chatAssistant.addOpenedChangeListener(ev -> sidePanel.setVisible(ev.isOpened()));
```

### Styling

The resize handles are thin strips along the window's edges that respond only where they can resize
it, so the content can reach the edges. Without the window's padding, the content lays out its own
spacing:

```java
chatAssistant.addWindowThemeVariants(WindowVariant.NO_PADDING);
chatAssistant.setResizeIndicatorsVisible(true);
chatAssistant.setResizeIndicatorStyle(ResizeIndicatorStyle.GRIP); // ARROW by default
chatAssistant.setResizeIndicatorsOnHover(true);
```

The handles and indicators can be restyled with the custom properties
`--fc-chat-assistant-resize-edge-size`, `--fc-chat-assistant-resize-corner-size`,
`--fc-chat-assistant-resize-indicator-color`, `--fc-chat-assistant-resize-indicator-size` and
`--fc-chat-assistant-resize-indicator-thickness`.

### Keyboard shortcut

A key combination opens and closes the window from anywhere on the page, as a click on the button
does, and is announced to assistive technology. On a Mac, Alt is the Option key:

```java
chatAssistant.setOpenShortcut(Key.KEY_K, KeyModifier.ALT, KeyModifier.SHIFT);
```

### Desktop and mobile

In mobile mode the window opens as a full-screen dialog. With a breakpoint, the component switches
between both modes as the viewport crosses it:

```java
ChatAssistant<Message> chatAssistant = ChatAssistant.<Message>builder()
    .mobileBreakpoint(768)
    .build();

chatAssistant.addModeChangedListener(ev -> adjustLayout(ev.getMode()));
chatAssistant.addScreenSizeListener(500, null, ev -> compactHeader(ev.getDirection()));
chatAssistant.setMode(ChatAssistantMode.MOBILE); // or set the mode explicitly
```

## Special configuration when using Spring

By default, Vaadin Flow only includes ```com/vaadin/flow/component``` to be always scanned for UI components and views. For this reason, the add-on might need to be allowed in order to display correctly. 

To do so, just add ```com.flowingcode``` to the ```vaadin.allowed-packages``` property in ```src/main/resources/application.properties```, like:

```
vaadin.allowed-packages = com.vaadin,org.vaadin,dev.hilla,com.flowingcode
```
 
More information on Spring scanning configuration [here](https://vaadin.com/docs/latest/integrations/spring/configuration/#configure-the-scanning-of-packages).
