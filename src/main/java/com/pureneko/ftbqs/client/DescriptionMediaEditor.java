// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 pureneko
package com.pureneko.ftbqs.client;

import com.pureneko.ftbqs.media.MediaSpec;

/** Implemented on FTB's description editor by the client mixin. */
public interface DescriptionMediaEditor {
  void ftbqs$openMedia(MediaSpec.Kind kind);
}
