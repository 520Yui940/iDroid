// SPDX-License-Identifier: GPL-3.0-or-later

#include "identity.h"

#include <fcntl.h>
#include <unistd.h>

#include <cstdio>
#include <initializer_list>
#include <cstdlib>
#include <cstring>

#include "path.h"

namespace idroid::identity {
namespace {

Identity g_id;
bool g_loaded = false;
unsigned g_scale = 3;
bool g_model_overridden = false;
char g_model_number[16] = "MPUX3";
char g_reg_model[16] = "A2649";
char g_marketing_name[32] = "iPhone 14";

void set(char* dst, size_t cap, const char* v) { snprintf(dst, cap, "%s", v); }

void apply(const char* k, const char* v) {
  if (!*v) return;
  if (!strcmp(k, "machine")) set(g_id.machine, sizeof g_id.machine, v);
  else if (!strcmp(k, "board")) set(g_id.board, sizeof g_id.board, v);
  else if (!strcmp(k, "target_type")) set(g_id.target_type, sizeof g_id.target_type, v);
  else if (!strcmp(k, "hostname")) set(g_id.hostname, sizeof g_id.hostname, v);
  else if (!strcmp(k, "os_build")) set(g_id.os_build, sizeof g_id.os_build, v);
  else if (!strcmp(k, "os_version")) set(g_id.os_version, sizeof g_id.os_version, v);
  else if (!strcmp(k, "kern_version")) set(g_id.kern_version, sizeof g_id.kern_version, v);
  else if (!strcmp(k, "panel_width")) g_id.panel_width = static_cast<uint32_t>(atoi(v));
  else if (!strcmp(k, "panel_height")) g_id.panel_height = static_cast<uint32_t>(atoi(v));
  else if (!strcmp(k, "panel_ppi")) g_id.panel_ppi = static_cast<uint32_t>(atoi(v));
}

}  // namespace

const Identity& get() {
  if (g_loaded) return g_id;
  g_loaded = true;
  char hp[path::kMax];
  if (path::resolve("/System/Library/Caches/idroid/identity", true, hp) != 0) return g_id;
  int fd = open(hp, O_RDONLY | O_CLOEXEC);
  if (fd < 0) return g_id;
  char buf[2048];
  ssize_t n = read(fd, buf, sizeof buf - 1);
  close(fd);
  if (n <= 0) return g_id;
  buf[n] = 0;
  for (char* line = buf; line && *line;) {
    char* nl = strchr(line, '\n');
    if (nl) *nl = 0;
    if (char* eq = strchr(line, '=')) {
      *eq = 0;
      apply(line, eq + 1);
    }
    line = nl ? nl + 1 : nullptr;
  }
  if (!g_id.panel_width || !g_id.panel_height || !g_id.panel_ppi) {
    Identity phone;
    g_id.panel_width = phone.panel_width, g_id.panel_height = phone.panel_height, g_id.panel_ppi = phone.panel_ppi;
  }
  return g_id;
}

unsigned display_scale() { return g_scale; }

bool configure_display(const char* spec) {
  if (!phone()) return false;
  // Accept only the phone layouts offered by the app. No changes to the stored identity.
  for (unsigned points : {320u, 346u, 390u, 460u, 520u}) {
    for (unsigned scale : {2u, 3u}) {
      unsigned w = points * scale, h = 2 * ((points * 422 + 195) / 390) * scale;
      char mode[32];
      snprintf(mode, sizeof mode, "%ux%u@%u", w, h, scale);
      if (strcmp(spec, mode)) continue;
      g_id.panel_width = w;
      g_id.panel_height = h;
      g_id.panel_ppi = (460 * w + 585) / 1170;
      g_scale = scale;
      return true;
    }
  }
  return false;
}

bool configure_model(const char* preset) {
  if (!preset || !*preset || !strcmp(preset, "default")) return true;
  if (!phone()) return false;
  struct ModelPreset {
    const char* key;
    const char* machine;
    const char* board;
    const char* target;
    const char* model_num;
    const char* reg_num;
    const char* marketing;
  };
  static constexpr ModelPreset kPresets[] = {
      {"iphone15pm", "iPhone16,2", "D84AP", "D84", "MU663", "A3106", "iPhone 15 Pro Max"},
      {"iphone16p",  "iPhone17,1", "D93AP", "D93", "MYND3", "A3293", "iPhone 16 Pro"},
      {"iphone16pm", "iPhone17,2", "D94AP", "D94", "MYW63", "A3296", "iPhone 16 Pro Max"},
      {"iphone17p",  "iPhone18,1", "V53AP", "V53", "MG8G4", "A3523", "iPhone 17 Pro"},
      {"iphone17pm", "iPhone18,2", "V54AP", "V54", "MG8L4", "A3526", "iPhone 17 Pro Max"},
      {"iphone18pm", "iPhone19,3", "V64AP", "V64", "MF0L4", "A3626", "iPhone 18 Pro Max"},
  };
  for (const auto& p : kPresets) {
    if (strcmp(preset, p.key)) continue;
    set(g_id.machine, sizeof g_id.machine, p.machine);
    set(g_id.board, sizeof g_id.board, p.board);
    set(g_id.target_type, sizeof g_id.target_type, p.target);
    set(g_model_number, sizeof g_model_number, p.model_num);
    set(g_reg_model, sizeof g_reg_model, p.reg_num);
    set(g_marketing_name, sizeof g_marketing_name, p.marketing);
    g_model_overridden = true;
    return true;
  }
  return false;
}

bool model_overridden() { return g_model_overridden; }
const char* model_number() { return g_model_number; }
const char* regulatory_model() { return g_reg_model; }
const char* marketing_name() { return g_marketing_name; }

bool phone() { return strncmp(get().machine, "iPhone", 6) == 0; }
bool watch() { return strncmp(get().machine, "Watch", 5) == 0; }
bool mac() { return strncmp(get().machine, "Mac", 3) == 0; }

bool ios() { return phone() || strncmp(get().machine, "iPad", 4) == 0; }

}  // namespace idroid::identity
