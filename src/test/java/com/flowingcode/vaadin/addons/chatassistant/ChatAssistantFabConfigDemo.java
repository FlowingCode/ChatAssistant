/*-
 * #%L
 * Chat Assistant Add-on
 * %%
 * Copyright (C) 2023 - 2026 Flowing Code
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *      http://www.apache.org/licenses/LICENSE-2.0
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */
package com.flowingcode.vaadin.addons.chatassistant;

import com.flowingcode.vaadin.addons.chatassistant.model.ChatPresentation;
import com.flowingcode.vaadin.addons.chatassistant.model.FabAction;
import com.flowingcode.vaadin.addons.chatassistant.model.FabMessage;
import com.flowingcode.vaadin.addons.chatassistant.model.FabVariant;
import com.flowingcode.vaadin.addons.chatassistant.model.Message;
import com.flowingcode.vaadin.addons.chatassistant.model.ResizeIndicatorStyle;
import com.flowingcode.vaadin.addons.chatassistant.model.WindowVariant;
import com.flowingcode.vaadin.addons.demo.DemoSource;
import com.flowingcode.vaadin.addons.demo.SourcePosition;
import com.vaadin.flow.component.Key;
import com.vaadin.flow.component.KeyModifier;
import com.vaadin.flow.component.avatar.Avatar;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.SvgIcon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@DemoSource(sourcePosition = SourcePosition.PRIMARY)
@PageTitle("FAB Configuration Demo")
@Route(value = "chat-assistant/fab-config-demo", layout = ChatAssistantDemoView.class)
@CssImport("./styles/chat-assistant-styles-demo.css")
public class ChatAssistantFabConfigDemo extends VerticalLayout {

  public ChatAssistantFabConfigDemo() {
    SvgIcon icon = new SvgIcon("chatbot.svg");

    // Build the assistant with a custom FAB icon and initial window size via the builder.
    ChatAssistant<Message> chatAssistant =
        ChatAssistant.<Message>builder().fabIcon(icon).width("400px").height("400px").build();

    // Size variants resize the FAB (and its icon): SMALL (50px) and LARGE (72px); removing the
    // active one restores the default (60px). Only one size is active at a time.
    Button small = new Button("Small", ev -> chatAssistant.addFabThemeVariants(FabVariant.SMALL));
    Button large = new Button("Large", ev -> chatAssistant.addFabThemeVariants(FabVariant.LARGE));
    Button defaultSize =
        new Button(
            "Default size",
            ev -> chatAssistant.removeFabThemeVariants(FabVariant.SMALL, FabVariant.LARGE));

    // Color variants accumulate, so replace the other colors before applying the chosen one; this
    // keeps the FAB showing exactly the selected color.
    Button success =
        new Button(
            "Success",
            ev -> {
              chatAssistant.removeFabThemeVariants(FabVariant.ERROR, FabVariant.LUMO_CONTRAST);
              chatAssistant.addFabThemeVariants(FabVariant.SUCCESS);
            });
    Button error =
        new Button(
            "Error",
            ev -> {
              chatAssistant.removeFabThemeVariants(FabVariant.SUCCESS, FabVariant.LUMO_CONTRAST);
              chatAssistant.addFabThemeVariants(FabVariant.ERROR);
            });
    Button contrast =
        new Button(
            "Contrast",
            ev -> {
              chatAssistant.removeFabThemeVariants(FabVariant.SUCCESS, FabVariant.ERROR);
              chatAssistant.addFabThemeVariants(FabVariant.LUMO_CONTRAST);
            });
    Button clearColors =
        new Button(
            "Clear colors",
            ev ->
                chatAssistant.removeFabThemeVariants(
                    FabVariant.SUCCESS, FabVariant.ERROR, FabVariant.LUMO_CONTRAST));

    // Lock down or free up the FAB and the window, and toggle the resize direction hints. Each
    // toggle shows a notification reporting the resulting state.
    Button movable =
        new Button(
            "Toggle movable",
            ev -> {
              chatAssistant.setFabMovable(!chatAssistant.isFabMovable());
              Notification.show("FAB movable: " + chatAssistant.isFabMovable());
            });
    Button resizable =
        new Button(
            "Toggle resizable",
            ev -> {
              chatAssistant.setWindowResizable(!chatAssistant.isWindowResizable());
              Notification.show("Window resizable: " + chatAssistant.isWindowResizable());
            });
    Button indicators =
        new Button(
            "Toggle resize hints",
            ev -> {
              chatAssistant.setResizeIndicatorsVisible(!chatAssistant.isResizeIndicatorsVisible());
              Notification.show(
                  "Resize hints visible: " + chatAssistant.isResizeIndicatorsVisible());
            });

    Button maximize =
        new Button(
            "Toggle maximized",
            ev -> {
              chatAssistant.setMaximized(!chatAssistant.isMaximized());
              chatAssistant.open();
            });
    // Or in the page, inline, where the layout puts it, as a side panel would
    Button inline =
        new Button(
            "Toggle inline",
            ev -> {
              boolean toInline = chatAssistant.getPresentation() == ChatPresentation.FLOATING;
              chatAssistant.setPresentation(
                  toInline ? ChatPresentation.INLINE : ChatPresentation.FLOATING);
              chatAssistant.setWidth(toInline ? "100%" : null);
              chatAssistant.setHeight(toInline ? "400px" : null);
              // This layout would otherwise shrink it to fit the page
              chatAssistant.getStyle().setFlexShrink(toInline ? "0" : null);
              chatAssistant.open();
            });
    Button grip =
        new Button(
            "Toggle grip hints",
            ev -> {
              chatAssistant.setResizeIndicatorStyle(
                  chatAssistant.getResizeIndicatorStyle() == ResizeIndicatorStyle.GRIP
                      ? ResizeIndicatorStyle.ARROW
                      : ResizeIndicatorStyle.GRIP);
              Notification.show("Resize hints: " + chatAssistant.getResizeIndicatorStyle());
            });
    Button hover =
        new Button(
            "Toggle hints on hover",
            ev -> {
              chatAssistant.setResizeIndicatorsOnHover(!chatAssistant.isResizeIndicatorsOnHover());
              Notification.show(
                  "Resize hints only on hover: " + chatAssistant.isResizeIndicatorsOnHover());
            });

    // A short message next to the FAB, which goes away after a while, when the user dismisses it
    // or when the chat window opens. Close the window first: no message is shown while it is open.
    Button greet =
        new Button(
            "Show message",
            ev ->
                chatAssistant.showFabMessage(
                    "Hi! Need help with this page? Ask me.", Duration.ofSeconds(8)));
    // A message may carry who sends it and when, and do something else than opening the window
    Button reply =
        new Button(
            "Show reply preview",
            ev ->
                chatAssistant.showFabMessage(
                    FabMessage.builder()
                        .text("I've checked your order. Could you confirm the address?")
                        .avatar(new Avatar("Ana Pérez"))
                        .senderName("Ana")
                        .timeLabel("2 min ago")
                        .onClick(() -> Notification.show("Open Ana's conversation"))
                        .build()));
    chatAssistant.addFabMessageClosedListener(
        ev -> Notification.show("Message closed: " + ev.getReason()));

    // With actions, the FAB shows them in a menu instead of opening the window
    Button actions =
        new Button(
            "Offer actions",
            ev -> {
              chatAssistant.close();
              chatAssistant.setFabActions(
                  List.of(
                      FabAction.builder()
                          .text("Ask the assistant")
                          .description("An answer right away")
                          .icon(VaadinIcon.MAGIC.create())
                          .build(),
                      FabAction.builder()
                          .text("Talk to support")
                          .description("Usually replies within a day")
                          .icon(new Avatar("Ana Pérez"))
                          .onClick(() -> Notification.show("Open the support conversation"))
                          .build(),
                      FabAction.builder()
                          .text("Report a problem with an order that was delivered late or"
                              + " arrived incomplete")
                          .description("Tell us the order number and what happened, and the"
                              + " team that handles deliveries will look into it, contact the"
                              + " carrier and get back to you with a solution, usually within"
                              + " two working days, or sooner when the order is urgent")
                          .icon(VaadinIcon.TRUCK.create())
                          .onClick(() -> Notification.show("Open the order form"))
                          .build(),
                      FabAction.builder()
                          .text("Documentation")
                          .icon(VaadinIcon.BOOK.create())
                          .onClick(() -> Notification.show("Open the documentation"))
                          .build()));
              chatAssistant.openFabMenu();
            });
    Button noActions =
        new Button("Open directly", ev -> chatAssistant.setFabActions(List.of()));

    // The window can show something else than the conversation, such as a home page; without the
    // window's padding, its banner reaches the edges
    Div banner = new Div(new H3("Hi there"), new Paragraph("How can we help you today?"));
    banner
        .getStyle()
        .set("padding", "var(--lumo-space-l)")
        .set("background", "var(--lumo-primary-color)")
        .set("color", "var(--lumo-primary-contrast-color)");
    Div home = new Div(banner);
    Button startChat =
        new Button("Start a conversation", ev -> chatAssistant.setWindowContent(null));
    startChat.getStyle().set("margin", "var(--lumo-space-l)");
    home.add(startChat);
    Button noPadding =
        new Button(
            "Toggle window padding",
            ev -> {
              if (chatAssistant.hasWindowThemeVariant(WindowVariant.NO_PADDING)) {
                chatAssistant.removeWindowThemeVariants(WindowVariant.NO_PADDING);
              } else {
                chatAssistant.addWindowThemeVariants(WindowVariant.NO_PADDING);
              }
            });
    // Or something else in place of the messages only, between the header and the footer
    Div details = new Div(new Paragraph("Details of what the conversation is about."));
    details.getStyle().set("padding", "var(--lumo-space-m)");
    Button showDetails =
        new Button(
            "Toggle body",
            ev ->
                chatAssistant.setBodyComponent(
                    chatAssistant.getBodyComponent().isPresent() ? null : details));
    Button showHome =
        new Button(
            "Show a home page",
            ev -> {
              chatAssistant.setWindowContent(home);
              chatAssistant.open();
            });
    Button showChat =
        new Button("Show the conversation", ev -> chatAssistant.setWindowContent(null));

    // The size the user gives the window can outlive the page, in the browser's local storage
    Button sizeMemory =
        new Button(
            "Toggle size memory",
            ev -> {
              chatAssistant.setWindowSizeMemory(
                  chatAssistant.getWindowSizeMemory().isZero() ? Duration.ofDays(30) : Duration.ZERO);
              Notification.show(
                  chatAssistant.getWindowSizeMemory().isZero()
                      ? "The window forgets its size on reload"
                      : "Resize the window and reload: it keeps its size for 30 days");
            });
    // A key combination opens and closes the window from anywhere on the page
    boolean[] shortcut = {false};
    Button openShortcut =
        new Button(
            "Toggle Alt+Shift+K",
            ev -> {
              shortcut[0] = !shortcut[0];
              if (shortcut[0]) {
                chatAssistant.setOpenShortcut(Key.KEY_K, KeyModifier.ALT, KeyModifier.SHIFT);
              } else {
                chatAssistant.setOpenShortcut(null);
              }
              Notification.show(
                  shortcut[0] ? "Alt+Shift+K opens and closes the window" : "No shortcut");
            });
    // The unread count can show in front of the page's title, so other tabs see it
    Button titleCount =
        new Button(
            "Toggle unread count in the title",
            ev -> {
              boolean shown = !chatAssistant.isUnreadCountInTitle();
              chatAssistant.setUnreadCountInTitle(shown);
              chatAssistant.setUnreadMessages(shown ? 3 : 0);
            });

    // Seed the conversation and open the window so the styling and resize hints are visible.
    chatAssistant.sendMessage(
        Message.builder()
            .content("Use the buttons to restyle the FAB.")
            .messageTime(LocalDateTime.now())
            .name("Assistant")
            .avatar("chatbot.png")
            .build());
    chatAssistant.setOpened(true);

    add(
        section("Size variants", small, large, defaultSize),
        section("Color variants", success, error, contrast, clearColors),
        section("Behavior", movable, resizable, indicators, grip, hover, maximize, inline),
        section("Message", greet, reply),
        section("Actions", actions, noActions),
        section("Window content", showHome, showChat, noPadding, showDetails),
        section("Page", sizeMemory, openShortcut, titleCount),
        chatAssistant);
  }

  /** A titled group of buttons whose row wraps on narrow screens. */
  private static VerticalLayout section(String title, Button... buttons) {
    Span heading = new Span(title);

    HorizontalLayout row = new HorizontalLayout(buttons);
    row.getStyle().set("flex-wrap", "wrap");

    VerticalLayout group = new VerticalLayout(heading, row);
    group.setPadding(false);
    group.setSpacing(false);
    return group;
  }
}
