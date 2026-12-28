[![Published on Vaadin Directory](https://img.shields.io/badge/Vaadin%20Directory-published-00b4f0.svg)](https://vaadin.com/directory/component/chat-assistant-add-on)
[![Stars on vaadin.com/directory](https://img.shields.io/vaadin-directory/star/chat-assistant-add-on.svg)](https://vaadin.com/directory/component/chat-assistant-add-on)
[![Build Status](https://github.com/FlowingCode/ChatAssistant/actions/workflows/maven.yml/badge.svg)](https://github.com/FlowingCode/ChatAssistant/actions/workflows/maven.yml)
[![Maven Central](https://img.shields.io/maven-central/v/org.vaadin.addons.flowingcode/chat-assistant-addon)](https://mvnrepository.com/artifact/org.vaadin.addons.flowingcode/chat-assistant-addon)
[![Javadoc](https://img.shields.io/badge/javadoc-00b4f0)](https://javadoc.flowingcode.com/artifact/org.vaadin.addons.flowingcode/chat-assistant-addon)

# Chat Assistant Add-on

Vaadin Add-on that displays a chat assistant in a floating window opened from a floating action
button (FAB), built with Vaadin web components.

<p align="center">
  <img src="docs/chat-assistant.png" width="880"
    alt="The chat window with its default look, a customized one with several participants, and the FAB showing a reply next to it">
</p>

## Features

* Send messages from the user or programmatically, and listen for messages written by the user.
* Toggle the chat window open/closed, or open it as a full-screen dialog on mobile.
* Markdown rendering, lazy loading via a `DataProvider`, and streaming ("generative") answers.
* Custom message renderers, header, footer and body, to make the window look like your app.
* Customizable floating action button (FAB): icon, size, color (`FabVariant` theme variants),
  corner position and margin, draggable or fixed, and viewport- or container-anchored placement.
* A short message next to the FAB, like a speech bubble, such as a greeting or the preview of a
  reply, with who sends it and what clicking it does.
* A menu of actions offered from the FAB instead of opening the window.
* Another component in the chat window in place of the conversation, such as a home page.
* A maximized window over the whole page, or the conversation shown inline where the page lays
  it out, such as a side panel.
* Resizable chat window with drag handles along its edges, optional resize indicators, and
  configurable initial size with min/max bounds, remembered across page loads if wanted.
* A key combination that opens and closes the window from anywhere on the page.
* The unread count on the FAB's badge, and in front of the page's title for other tabs.
* Responsive desktop/mobile modes with optional breakpoint-based auto-switching, plus listeners for
  mode changes and for the chat window crossing a size threshold.
* A fluent `ChatAssistant.builder()` to configure everything declaratively.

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

`ChatAssistant<T extends Message>` renders a floating action button (FAB) that opens a chat window.
Add it to any layout and send messages to it; it shows a FAB in the bottom-right corner by default.

```java
ChatAssistant<Message> chatAssistant = new ChatAssistant<>();
add(chatAssistant);

// Send a message programmatically (e.g. from the assistant).
chatAssistant.sendMessage(Message.builder()
    .name("Assistant")
    .content("Hello, I am here to assist you")
    .messageTime(LocalDateTime.now())
    .build());

// React to messages typed by the user.
chatAssistant.setSubmitListener(ev ->
    chatAssistant.sendMessage(Message.builder()
        .name("User")
        .content(ev.getValue())
        .messageTime(LocalDateTime.now())
        .build()));

// Open or close the window programmatically.
chatAssistant.setOpened(true);
```

### Configuring with the builder

Use `ChatAssistant.builder()` to configure the FAB and window declaratively:

```java
ChatAssistant<Message> chatAssistant = ChatAssistant.<Message>builder()
    .fabIcon(new SvgIcon("icons/my-icon.svg")) // custom FAB icon (defaults to a chatbot icon)
    .defaultFabPosition(FabPosition.BOTTOM_LEFT)
    .fabMovable(true)                           // allow dragging the FAB
    .resizable(true)                            // allow resizing the window
    .markdownEnabled(true)                      // render message content as Markdown
    .build();
```

Everything in the builder also has a setter, so the FAB and window can be reconfigured at runtime.

### Styling the FAB

```java
chatAssistant.setFabPosition(FabPosition.TOP_RIGHT); // move it (and set the reset corner)
chatAssistant.addFabThemeVariants(FabVariant.LARGE);        // grow the FAB (FabVariant.SMALL/LARGE)
chatAssistant.addFabThemeVariants(FabVariant.LUMO_CONTRAST); // recolor it (color variants)
chatAssistant.setResizeIndicatorsVisible(true);     // show resize-direction hints
```

### Sizing the window

```java
chatAssistant.setWindowWidth("400px");
chatAssistant.setWindowHeight("500px");
chatAssistant.setWindowMinWidth(300);   // bounds honored on open and while resizing
chatAssistant.setWindowMaxWidth(700);
```

The window can also keep the size the user gave it across page loads, in the browser's local
storage, for as long as the user comes back within the given time:

```java
chatAssistant.setWindowSizeMemory(Duration.ofDays(30));
```

### Maximizing the window

The window can cover the whole page, and come back to the size it had; Escape brings it back too:

```java
chatAssistant.setMaximized(true);
chatAssistant.addMaximizedChangedListener(ev -> updateButton(ev.isMaximized()));
```

### Showing the conversation inline

Instead of a floating window opened from the FAB, the conversation can show in the assistant's own
box, where the page lays it out, such as a side panel. The FAB is not shown; the page opens and
closes the conversation, and hears when the user closes it:

```java
chatAssistant.setPresentation(ChatPresentation.INLINE);
chatAssistant.setSizeFull();
sidePanel.add(chatAssistant);

helpButton.addClickListener(ev -> chatAssistant.setOpened(!chatAssistant.isOpened()));
chatAssistant.addOpenedChangeListener(ev -> sidePanel.setVisible(ev.isOpened()));
```

### Styling the window

The window's resize handles are thin strips along its edges that take the pointer only while they
can resize the window, so what the window shows can reach its edges. Without the window's padding,
a component in it lays out its own spacing:

```java
chatAssistant.addWindowThemeVariants(WindowVariant.NO_PADDING);
chatAssistant.setResizeIndicatorsVisible(true);
chatAssistant.setResizeIndicatorStyle(ResizeIndicatorStyle.GRIP); // or ARROW, the default
chatAssistant.setResizeIndicatorsOnHover(true);                   // only while pointed at
```

The handles and the indicators can be restyled with the custom properties
`--fc-chat-assistant-resize-edge-size`, `--fc-chat-assistant-resize-corner-size`,
`--fc-chat-assistant-resize-indicator-color`, `--fc-chat-assistant-resize-indicator-size` and
`--fc-chat-assistant-resize-indicator-thickness`.

### Opening with the keyboard

A key combination can open and close the window from anywhere on the page, as a click on the FAB
does:

```java
chatAssistant.setOpenShortcut(Key.KEY_K, KeyModifier.ALT, KeyModifier.SHIFT);
```

### Unread messages

The FAB's badge shows the number given to `setUnreadMessages`. The page's title can show it too,
as in "(3) Inbox", so that it can be seen from other tabs:

```java
chatAssistant.setUnreadCountInTitle(true);
chatAssistant.setUnreadMessages(3);
```

### Showing something else in the window

The window can show another component in place of the conversation, such as a home page with the
ways to get help. The component fills the window without the padding of the conversation, and
the conversation keeps its state while hidden:

```java
chatAssistant.setWindowContent(home); // show the home page
chatAssistant.setWindowContent(null); // show the conversation again
```

To keep the header and the footer, show the component in place of the messages only:

```java
chatAssistant.setBodyComponent(details); // between the header and the footer
chatAssistant.setBodyComponent(null);    // the messages again
```

### Responsive / mobile mode

In `MOBILE` mode the chat opens as a full-screen dialog. Set a breakpoint to switch automatically
between desktop (anchored popover) and mobile as the viewport crosses it:

```java
ChatAssistant<Message> chatAssistant = ChatAssistant.<Message>builder()
    .mobileBreakpoint(768) // auto-switch to mobile below 768px (auto-switching is opt-in)
    .build();

chatAssistant.addModeChangedListener(ev -> Notification.show("Now in " + ev.getMode() + " mode"));
chatAssistant.setMode(ChatAssistantMode.MOBILE); // or switch manually
```

## Special configuration when using Spring

By default, Vaadin Flow only includes ```com/vaadin/flow/component``` to be always scanned for UI components and views. For this reason, the add-on might need to be allowed in order to display correctly. 

To do so, just add ```com.flowingcode``` to the ```vaadin.allowed-packages``` property in ```src/main/resources/application.properties```, like:

```
vaadin.allowed-packages = com.vaadin,org.vaadin,dev.hilla,com.flowingcode
```
 
More information on Spring scanning configuration [here](https://vaadin.com/docs/latest/integrations/spring/configuration/#configure-the-scanning-of-packages).
