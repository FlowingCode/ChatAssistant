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
package com.flowingcode.vaadin.addons.chatassistant.model;

/**
 * Where the chat assistant shows the conversation.
 *
 * @since 5.3.0
 */
public enum ChatPresentation {

  /** In a window that floats over the page, opened from the FAB; the default. */
  FLOATING,

  /**
   * In the assistant's own box, where its parent lays it out, such as a side panel; without the
   * FAB and its window.
   */
  INLINE
}
