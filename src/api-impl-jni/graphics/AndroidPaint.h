#include "pango/pango-layout.h"
#include <gdk/gdk.h>
#include <gsk/gsk.h>
#include <pango/pango.h>

enum {
	ANDROID_GRADIENT_LINEAR = 0,
	ANDROID_GRADIENT_RADIAL = 1,
	ANDROID_GRADIENT_SWEEP = 2,
};

struct AndroidPaint {
	GdkRGBA color;
	GskStroke *gsk_stroke;
	PangoFontDescription *font;
	PangoAlignment alignment;
	graphene_matrix_t color_matrix;
	graphene_vec4_t color_offset;
	bool is_fill : 1;
	bool is_stroke : 1;
	bool use_color_filter : 1;
	bool has_gradient : 1;
	int grad_type; /* 0 linear, 1 radial, 2 sweep */
	float grad_x0, grad_y0, grad_x1, grad_y1;
	float grad_cx, grad_cy, grad_radius;
	int grad_count;
	int grad_repeat;
	GdkRGBA *grad_colors;
	float *grad_positions;
};
