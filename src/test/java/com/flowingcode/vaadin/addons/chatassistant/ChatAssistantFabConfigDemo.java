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
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.dependency.CssImport;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.icon.SvgIcon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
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

    // Size variants resize the FAB (and its icon): SMALL (50px) and LARGE (72px); without either,
    // it has the default size (60px). Only one size is active at a time.
    RadioButtonGroup<String> size = new RadioButtonGroup<>("Size", "Small", "Default", "Large");
    size.setValue("Default");
    size.addValueChangeListener(
        ev -> {
          chatAssistant.removeFabThemeVariants(FabVariant.SMALL, FabVariant.LARGE);
          switch (ev.getValue()) {
            case "Small" -> chatAssistant.addFabThemeVariants(FabVariant.SMALL);
            case "Large" -> chatAssistant.addFabThemeVariants(FabVariant.LARGE);
            default -> {}
          }
        });

    // Color variants accumulate, so the other colors are removed before applying the chosen one;
    // this keeps the FAB showing exactly the selected color.
    RadioButtonGroup<String> color =
        new RadioButtonGroup<>("Color", "Primary", "Success", "Error", "Contrast");
    color.setValue("Primary");
    color.addValueChangeListener(
        ev -> {
          chatAssistant.removeFabThemeVariants(
              FabVariant.SUCCESS, FabVariant.ERROR, FabVariant.LUMO_CONTRAST);
          switch (ev.getValue()) {
            case "Success" -> chatAssistant.addFabThemeVariants(FabVariant.SUCCESS);
            case "Error" -> chatAssistant.addFabThemeVariants(FabVariant.ERROR);
            case "Contrast" -> chatAssistant.addFabThemeVariants(FabVariant.LUMO_CONTRAST);
            default -> {}
          }
        });

    // Lock down or free up the FAB and the window
    Checkbox movable = new Checkbox("The FAB can be dragged", chatAssistant.isFabMovable());
    movable.addValueChangeListener(ev -> chatAssistant.setFabMovable(ev.getValue()));
    Checkbox resizable =
        new Checkbox("The window can be resized", chatAssistant.isWindowResizable());
    resizable.addValueChangeListener(ev -> chatAssistant.setWindowResizable(ev.getValue()));

    // Hints on the window's edges tell that it can be resized: arrows or grips, always or only
    // while the pointer is on an edge
    Checkbox indicators =
        new Checkbox("Show resize hints", chatAssistant.isResizeIndicatorsVisible());
    indicators.addValueChangeListener(
        ev -> chatAssistant.setResizeIndicatorsVisible(ev.getValue()));
    RadioButtonGroup<ResizeIndicatorStyle> grip =
        new RadioButtonGroup<>("Hint style", ResizeIndicatorStyle.values());
    grip.setValue(chatAssistant.getResizeIndicatorStyle());
    grip.setItemLabelGenerator(style -> style == ResizeIndicatorStyle.GRIP ? "Grips" : "Arrows");
    grip.addValueChangeListener(ev -> chatAssistant.setResizeIndicatorStyle(ev.getValue()));
    Checkbox hover =
        new Checkbox("Only while pointed at", chatAssistant.isResizeIndicatorsOnHover());
    hover.addValueChangeListener(ev -> chatAssistant.setResizeIndicatorsOnHover(ev.getValue()));

    // The window can cover the whole page; Escape brings it back, which the checkbox follows
    Checkbox maximize = new Checkbox("Maximized", chatAssistant.isMaximized());
    maximize.addValueChangeListener(
        ev -> {
          if (ev.isFromClient()) {
            chatAssistant.setMaximized(ev.getValue());
            chatAssistant.open();
          }
        });
    chatAssistant.addMaximizedChangedListener(ev -> maximize.setValue(ev.isMaximized()));
    // Or show in the page, inline, where the layout puts it, as a side panel would
    Checkbox inline = new Checkbox("Inline, in the page", false);
    inline.addValueChangeListener(
        ev -> {
          boolean toInline = ev.getValue();
          chatAssistant.setPresentation(
              toInline ? ChatPresentation.INLINE : ChatPresentation.FLOATING);
          chatAssistant.setWidth(toInline ? "100%" : null);
          chatAssistant.setHeight(toInline ? "400px" : null);
          // This layout would otherwise shrink it to fit the page
          chatAssistant.getStyle().setFlexShrink(toInline ? "0" : null);
          chatAssistant.open();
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
    Checkbox noPadding = new Checkbox("Without the window's padding", false);
    noPadding.addValueChangeListener(
        ev -> {
          if (ev.getValue()) {
            chatAssistant.addWindowThemeVariants(WindowVariant.NO_PADDING);
          } else {
            chatAssistant.removeWindowThemeVariants(WindowVariant.NO_PADDING);
          }
        });
    // Or something else in place of the messages only, between the header and the footer
    Div details = new Div(new Paragraph("Details of what the conversation is about."));
    details.getStyle().set("padding", "var(--lumo-space-m)");
    Checkbox showDetails = new Checkbox("Details in place of the messages", false);
    showDetails.addValueChangeListener(
        ev -> chatAssistant.setBodyComponent(ev.getValue() ? details : null));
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
    Checkbox sizeMemory = new Checkbox("Remember the window's size for 30 days", false);
    sizeMemory.setHelperText("Resize the window and reload the page");
    sizeMemory.addValueChangeListener(
        ev -> chatAssistant.setWindowSizeMemory(ev.getValue() ? Duration.ofDays(30) : Duration.ZERO));
    // A key combination opens and closes the window from anywhere on the page
    Checkbox openShortcut = new Checkbox("Open and close with Alt+Shift+K", false);
    openShortcut.setHelperText("Option+Shift+K on a Mac");
    openShortcut.addValueChangeListener(
        ev -> {
          if (ev.getValue()) {
            chatAssistant.setOpenShortcut(Key.KEY_K, KeyModifier.ALT, KeyModifier.SHIFT);
          } else {
            chatAssistant.setOpenShortcut(null);
          }
        });
    // The unread count can show in front of the page's title, so other tabs see it
    Checkbox titleCount = new Checkbox("Unread count in the page's title", false);
    titleCount.setHelperText("Marks 3 messages as unread");
    titleCount.addValueChangeListener(
        ev -> {
          chatAssistant.setUnreadCountInTitle(ev.getValue());
          chatAssistant.setUnreadMessages(ev.getValue() ? 3 : 0);
        });

    // Seed the conversation and open the window so the styling and resize hints are visible.
    chatAssistant.sendMessage(
        Message.builder()
            .content("Use the controls to try out the FAB and the window.")
            .messageTime(LocalDateTime.now())
            .name("Assistant")
            .avatar("chatbot.png")
            .build());
    chatAssistant.setOpened(true);

    add(
        DemoSection.grid(
            new DemoSection(VaadinIcon.PALETTE, "Floating button",
                "Its size and color, as theme variants", size, color),
            new DemoSection(VaadinIcon.ARROWS, "Moving and resizing",
                "What the user can do with the FAB and the window", movable, resizable),
            new DemoSection(VaadinIcon.EXPAND_SQUARE, "Resize hints",
                "How the window tells that its edges can be dragged", indicators, grip, hover),
            new DemoSection(VaadinIcon.LAPTOP, "Presentation",
                "Over the whole page, or inline where the page lays it out", maximize, inline),
            new DemoSection(VaadinIcon.COMMENT_ELLIPSIS, "Message next to the FAB",
                "A greeting or the preview of a reply; close the window to see it", greet, reply),
            new DemoSection(VaadinIcon.LIST_UL, "Menu of actions",
                "Choices the FAB offers instead of opening the window", actions, noActions),
            new DemoSection(VaadinIcon.BROWSER, "Window content",
                "Something else in place of the conversation", showHome, showChat, noPadding,
                showDetails),
            new DemoSection(VaadinIcon.KEYBOARD, "Page integration",
                "Remembering, reaching and announcing the chat", sizeMemory, openShortcut,
                titleCount)),
        chatAssistant);
  }
}
