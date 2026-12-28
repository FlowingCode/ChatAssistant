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

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;

/**
 * A card of the demos grouping the controls of one feature: an icon, a title, a line telling what
 * it is about, and the controls.
 */
@SuppressWarnings("serial")
class DemoSection extends Div {

  DemoSection(VaadinIcon icon, String title, String subtitle, Component... controls) {
    addClassName("demo-section");

    Div badge = new Div(icon.create());
    badge.addClassName("demo-section-icon");
    Span heading = new Span(title);
    heading.addClassName("demo-section-title");
    Span description = new Span(subtitle);
    description.addClassName("demo-section-subtitle");
    Div titles = new Div(heading, description);
    titles.addClassName("demo-section-titles");
    Div header = new Div(badge, titles);
    header.addClassName("demo-section-header");

    Div body = new Div(controls);
    body.addClassName("demo-section-controls");
    add(header, body);
  }

  /** Makes the card take the whole row, as one with room to write in */
  DemoSection wide() {
    addClassName("demo-section-wide");
    return this;
  }

  /** The cards of a demo, side by side where there is room for them. */
  static Div grid(DemoSection... sections) {
    Div grid = new Div(sections);
    grid.addClassName("demo-sections");
    return grid;
  }
}
