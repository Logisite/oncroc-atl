#include <graphene.h>
#include <string.h>
#include <gtk/gtk.h>
#include <pango/pango.h>

#include "../defines.h"
#include "AndroidPaint.h"

#include "../generated_headers/android_atl_GskCanvas.h"

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawBitmap__JJIIIIJ(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong texture_ptr, jint x, jint y, jint width, jint height, jlong paint_ptr)
{
	GdkSnapshot *snapshot = (GdkSnapshot *)_PTR(snapshot_ptr);
	GdkTexture *texture = GDK_TEXTURE(_PTR(texture_ptr));
	struct AndroidPaint *paint = _PTR(paint_ptr);
	if (paint->use_color_filter) {
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	}
	gtk_snapshot_append_texture(snapshot, texture, &GRAPHENE_RECT_INIT(x, y, width, height));
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawBitmap__JJIIIIIIIIJ(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong texture_ptr, jint x, jint y, jint width, jint height, jint src_x, jint src_y, jint src_width, jint src_height, jlong paint_ptr)
{
	GdkSnapshot *snapshot = (GdkSnapshot *)_PTR(snapshot_ptr);
	GdkTexture *texture = GDK_TEXTURE(_PTR(texture_ptr));
	struct AndroidPaint *paint = _PTR(paint_ptr);
	if (paint->use_color_filter) {
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	}
	gtk_snapshot_push_clip(snapshot, &GRAPHENE_RECT_INIT(x, y, width, height));
	float xscale = width / (float)src_width;
	float yscale = height / (float)src_height;
	float scaled_width = gdk_texture_get_width(texture) * xscale;
	float scaled_height = gdk_texture_get_height(texture) * yscale;
	gtk_snapshot_append_texture(snapshot, texture, &GRAPHENE_RECT_INIT(x - src_x * xscale, y - src_y * yscale, scaled_width, scaled_height));
	gtk_snapshot_pop(snapshot);
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
}

static int compare_color_stops(const void *a, const void *b)
{
	const GskColorStop *sa = a;
	const GskColorStop *sb = b;

	if (sa->offset < sb->offset)
		return -1;
	if (sa->offset > sb->offset)
		return 1;
	return 0;
}

static GskRenderNode *make_gradient_node(struct AndroidPaint *paint, const graphene_rect_t *bounds)
{
	GskColorStop *stops;
	GskRenderNode *node;
	int count = paint->grad_count;
	int n = 0;
	int i;

	if (!paint->has_gradient || count <= 0)
		return NULL;

	stops = g_new(GskColorStop, count + 2);
	for (i = 0; i < count; i++) {
		float offset = paint->grad_positions ? paint->grad_positions[i]
			: (count > 1 ? (float)i / (count - 1) : 0.0f);
		stops[n].offset = offset < 0.0f ? 0.0f : (offset > 1.0f ? 1.0f : offset);
		stops[n].color = paint->grad_colors[i];
		n++;
	}
	qsort(stops, n, sizeof(GskColorStop), compare_color_stops);

	/* Extend to the full 0..1 domain like Skia: before the first stop the
	 * first color, after the last the last color, so CLAMP and REPEAT tile
	 * exactly the same interval as Android. */
	if (stops[0].offset > 0.0f) {
		memmove(&stops[1], &stops[0], n * sizeof(GskColorStop));
		stops[0].offset = 0.0f;
		stops[0].color = stops[1].color;
		n++;
	}
	if (stops[n - 1].offset < 1.0f) {
		stops[n] = stops[n - 1];
		stops[n].offset = 1.0f;
		n++;
	}

	switch (paint->grad_type) {
	case ANDROID_GRADIENT_RADIAL: {
		graphene_point_t center = GRAPHENE_POINT_INIT(paint->grad_cx, paint->grad_cy);
		if (paint->grad_repeat)
			node = gsk_repeating_radial_gradient_node_new(bounds, &center, paint->grad_radius, paint->grad_radius, 0.0f, 1.0f, stops, n);
		else
			node = gsk_radial_gradient_node_new(bounds, &center, paint->grad_radius, paint->grad_radius, 0.0f, 1.0f, stops, n);
		break;
	}
	case ANDROID_GRADIENT_SWEEP: {
		graphene_point_t center = GRAPHENE_POINT_INIT(paint->grad_cx, paint->grad_cy);
		/* GSK's conic gradient points up at rotation 0 and adds stops
		 * clockwise; Android's sweep starts at 3 o'clock. */
		node = gsk_conic_gradient_node_new(bounds, &center, 90.0f, stops, n);
		break;
	}
	case ANDROID_GRADIENT_LINEAR:
	default: {
		graphene_point_t start = GRAPHENE_POINT_INIT(paint->grad_x0, paint->grad_y0);
		graphene_point_t end = GRAPHENE_POINT_INIT(paint->grad_x1, paint->grad_y1);
		if (paint->grad_repeat)
			node = gsk_repeating_linear_gradient_node_new(bounds, &start, &end, stops, n);
		else
			node = gsk_linear_gradient_node_new(bounds, &start, &end, stops, n);
		break;
	}
	}
	g_free(stops);
	return node;
}

static void append_paint_fill(GdkSnapshot *snapshot, GskPath *path, GskFillRule rule, struct AndroidPaint *paint)
{
	graphene_rect_t bounds;
	GskRenderNode *gradient;

	if (!paint->has_gradient) {
		gtk_snapshot_append_fill(snapshot, path, rule, &paint->color);
		return;
	}
	gsk_path_get_bounds(path, &bounds);
	gradient = make_gradient_node(paint, &bounds);
	if (!gradient) {
		gtk_snapshot_append_fill(snapshot, path, rule, &paint->color);
		return;
	}
	gtk_snapshot_push_mask(snapshot, GSK_MASK_MODE_ALPHA);
	gtk_snapshot_append_fill(snapshot, path, rule, &(GdkRGBA){1, 1, 1, 1});
	gtk_snapshot_append_node(snapshot, gradient);
	gtk_snapshot_pop(snapshot);
	gsk_render_node_unref(gradient);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawRect(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat left, jfloat top, jfloat right, jfloat bottom, jlong paint_ptr)
{
	GdkSnapshot *snapshot = (GdkSnapshot *)_PTR(snapshot_ptr);
	struct AndroidPaint *paint = _PTR(paint_ptr);
	graphene_rect_t bounds = GRAPHENE_RECT_INIT(left, top, right - left, bottom - top);
	if (paint->use_color_filter)
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	if (paint->has_gradient) {
		GskPathBuilder *builder = gsk_path_builder_new();
		GskPath *rect_path;

		gsk_path_builder_add_rect(builder, &bounds);
		rect_path = gsk_path_builder_free_to_path(builder);
		append_paint_fill(snapshot, rect_path, GSK_FILL_RULE_WINDING, paint);
		gsk_path_unref(rect_path);
	} else {
		gtk_snapshot_append_color(snapshot, &paint->color, &bounds);
	}
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawPath(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong path_ptr, jint fill_rule, jlong paint_ptr)
{
	GtkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	GskPath *path = _PTR(path_ptr);
	struct AndroidPaint *paint = _PTR(paint_ptr);
	if (paint->use_color_filter)
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	if (paint->is_stroke) {
		gtk_snapshot_append_stroke(snapshot, path, paint->gsk_stroke, &paint->color);
	}
	if (paint->is_fill) {
		append_paint_fill(snapshot, path, fill_rule, paint);
	}
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1translate(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat dx, jfloat dy)
{
	GtkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));

	gtk_snapshot_translate(snapshot, &GRAPHENE_POINT_INIT(dx, dy));
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1rotate(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat angle)
{
	GtkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	gtk_snapshot_rotate(snapshot, angle);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1save(JNIEnv *env, jclass this_class, jlong snapshot_ptr)
{
	GtkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));

	gtk_snapshot_save(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1restore(JNIEnv *env, jclass this_class, jlong snapshot_ptr)
{
	GtkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));

	gtk_snapshot_restore(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawLine(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat x0, jfloat y0, jfloat x1, jfloat y1, jlong paint_ptr)
{
	if (isnan(x0) || isnan(y0) || isnan(x1) || isnan(y1)) {
		return;
	}
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	struct AndroidPaint *paint = _PTR(paint_ptr);
	gtk_snapshot_save(snapshot);
	gtk_snapshot_translate(snapshot, &GRAPHENE_POINT_INIT(x0, y0));
	float rotation = atan2(y1 - y0, x1 - x0);
	gtk_snapshot_rotate(snapshot, rotation * 180 / M_PI);
	float length = sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
	float stroke_width = gsk_stroke_get_line_width(paint->gsk_stroke);
	if (paint->use_color_filter)
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	gtk_snapshot_append_color(snapshot, &paint->color, &GRAPHENE_RECT_INIT(0, -stroke_width / 2, length, stroke_width));
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
	gtk_snapshot_restore(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawLines(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloatArray points_arr, jint offset, jint count, jlong paint_ptr)
{
	jfloat *points = (*env)->GetFloatArrayElements(env, points_arr, NULL);
	for (int i = offset; i < count; i++)
		Java_android_atl_GskCanvas_native_1drawLine(env, this_class, snapshot_ptr, points[i + 0], points[i + 1], points[i + 2], points[i + 3], paint_ptr);
	(*env)->ReleaseFloatArrayElements(env, points_arr, points, 0);
}

extern GtkWidget *window;

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawText(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jstring text, jfloat x, jfloat y, jlong paint_ptr)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	struct AndroidPaint *paint = _PTR(paint_ptr);
	PangoLayout *layout = pango_layout_new(gtk_widget_get_pango_context(window));
	pango_layout_set_font_description(layout, paint->font);
	const char *str = (*env)->GetStringUTFChars(env, text, NULL);
	pango_layout_set_text(layout, str, -1);
	(*env)->ReleaseStringUTFChars(env, text, str);
	PangoRectangle rect;
	pango_layout_get_pixel_extents(layout, NULL, &rect);
	y -= (float)pango_layout_get_baseline(layout) / PANGO_SCALE;
	if (paint->alignment == PANGO_ALIGN_CENTER)
		x -= rect.width / 2.f;
	else if (paint->alignment == PANGO_ALIGN_RIGHT)
		x -= rect.width;
	if (paint->use_color_filter)
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	gtk_snapshot_translate(snapshot, &GRAPHENE_POINT_INIT(x, y));
	gtk_snapshot_append_layout(snapshot, layout, &paint->color);
	gtk_snapshot_translate(snapshot, &GRAPHENE_POINT_INIT(-x, -y));
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
	g_object_unref(layout);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawRoundRect(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat left, jfloat top, jfloat right, jfloat bottom, jfloat rx, jfloat ry, jlong paint_ptr)
{
	GdkSnapshot *snapshot = (GdkSnapshot *)_PTR(snapshot_ptr);
	struct AndroidPaint *paint = _PTR(paint_ptr);
	GdkRGBA gdk_color[4];
	for (int i = 0; i < 4; i++) {
		gdk_color[i].red = paint->color.red;
		gdk_color[i].green = paint->color.green;
		gdk_color[i].blue = paint->color.blue;
		gdk_color[i].alpha = paint->color.alpha;
	}
	GskRoundedRect round_rect = {
		.bounds = GRAPHENE_RECT_INIT(left, top, right - left, bottom - top),
		.corner = {{rx, ry}, {rx, ry}, {rx, ry}, {rx, ry}},
	};
	float width = gsk_stroke_get_line_width(paint->gsk_stroke);
	const float widths[4] = {width, width, width, width};
	if (paint->use_color_filter)
		gtk_snapshot_push_color_matrix(snapshot, &paint->color_matrix, &paint->color_offset);
	if (paint->is_fill) {
		gtk_snapshot_push_rounded_clip(snapshot, &round_rect);
		if (paint->has_gradient) {
			GskRenderNode *gradient = make_gradient_node(paint, &round_rect.bounds);

			if (gradient) {
				gtk_snapshot_append_node(snapshot, gradient);
				gsk_render_node_unref(gradient);
			} else {
				gtk_snapshot_append_color(snapshot, gdk_color, &round_rect.bounds);
			}
		} else {
			gtk_snapshot_append_color(snapshot, gdk_color, &round_rect.bounds);
		}
		gtk_snapshot_pop(snapshot);
	}
	if (paint->is_stroke) {
		gtk_snapshot_append_border(snapshot, &round_rect, widths, gdk_color);
	}
	if (paint->use_color_filter)
		gtk_snapshot_pop(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1scale(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat x, jfloat y)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	gtk_snapshot_scale(snapshot, x, y);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1concat(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong matrix_ptr)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));

	graphene_matrix_t *matrix = (graphene_matrix_t *)_PTR(matrix_ptr);
	gtk_snapshot_transform_matrix(snapshot, matrix);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1clipRect(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat left, jfloat top, jfloat right, jfloat bottom)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	gtk_snapshot_push_clip(snapshot, &GRAPHENE_RECT_INIT(left, top, right - left, bottom - top));
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1pop(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jint count)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	while (count--)
		gtk_snapshot_pop(snapshot);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1drawRenderNode(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong node_ptr)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	GskRenderNode *node = _PTR(node_ptr);
	gtk_snapshot_append_node(snapshot, node);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1clipPath(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong path_ptr, jint fill_rule)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	GskPath *path = _PTR(path_ptr);
	/* Mask stays active until restore pops it (push_history). */
	gtk_snapshot_push_mask(snapshot, GSK_MASK_MODE_ALPHA);
	gtk_snapshot_append_fill(snapshot, path, fill_rule, &(GdkRGBA){1, 1, 1, 1});
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1pushOpacity(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat alpha)
{
	(void)env;
	(void)this_class;
	gtk_snapshot_push_opacity(((GtkSnapshot *)_PTR(snapshot_ptr)), alpha);
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1pushBlur(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jfloat radius)
{
	(void)env;
	(void)this_class;
	gtk_snapshot_push_blur(GTK_SNAPSHOT(_PTR(snapshot_ptr)), radius);
}

JNIEXPORT jboolean JNICALL Java_android_atl_GskCanvas_native_1push_1xfermode(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jint mode)
{
	GtkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));

	(void)env;
	(void)this_class;
	/* mode is android.graphics.PorterDuff.Mode.nativeInt (PorterDuff.java:
	 * CLEAR 0, SRC 1, DST 2, SRC_OVER 3, DST_OVER 4, SRC_IN 5, DST_IN 6,
	 * SRC_OUT 7, DST_OUT 8, SRC_ATOP 9, DST_ATOP 10, XOR 11, DARKEN 12,
	 * LIGHTEN 13, MULTIPLY 14, SCREEN 15, ADD 16, OVERLAY 17).
	 * GSK splits these into Porter-Duff compositing (exact) and
	 * separable blending (exact for the 5 below). */
	switch (mode) {
#if GTK_CHECK_VERSION(4, 22, 0)
	case 0: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_CLEAR); return JNI_TRUE;
	case 1: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_SOURCE); return JNI_TRUE;
	case 2: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_DEST); return JNI_TRUE;
	case 3: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_SOURCE_OVER_DEST); return JNI_TRUE;
	case 4: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_DEST_OVER_SOURCE); return JNI_TRUE;
	case 5: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_SOURCE_IN_DEST); return JNI_TRUE;
	case 6: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_DEST_IN_SOURCE); return JNI_TRUE;
	case 7: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_SOURCE_OUT_DEST); return JNI_TRUE;
	case 8: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_DEST_OUT_SOURCE); return JNI_TRUE;
	case 9: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_SOURCE_ATOP_DEST); return JNI_TRUE;
	case 10: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_DEST_ATOP_SOURCE); return JNI_TRUE;
	case 11: gtk_snapshot_push_composite(snapshot, GSK_PORTER_DUFF_XOR); return JNI_TRUE;
#endif
	case 12: gtk_snapshot_push_blend(snapshot, GSK_BLEND_MODE_DARKEN); return JNI_TRUE;
	case 13: gtk_snapshot_push_blend(snapshot, GSK_BLEND_MODE_LIGHTEN); return JNI_TRUE;
	case 14: gtk_snapshot_push_blend(snapshot, GSK_BLEND_MODE_MULTIPLY); return JNI_TRUE;
	case 15: gtk_snapshot_push_blend(snapshot, GSK_BLEND_MODE_SCREEN); return JNI_TRUE;
	case 17: gtk_snapshot_push_blend(snapshot, GSK_BLEND_MODE_OVERLAY); return JNI_TRUE;
	default: return JNI_FALSE; /* ADD (16) has no GSK equivalent */
	}
}

JNIEXPORT void JNICALL Java_android_atl_GskCanvas_native_1clipPathDifference(JNIEnv *env, jclass this_class, jlong snapshot_ptr, jlong path_ptr, jint fill_rule)
{
	GdkSnapshot *snapshot = GTK_SNAPSHOT(_PTR(snapshot_ptr));
	GskPathBuilder *builder = gsk_path_builder_new();
	graphene_rect_t huge = GRAPHENE_RECT_INIT(-100000, -100000, 200000, 200000);
	GskPath *mask_path;

	(void)env;
	(void)this_class;
	(void)fill_rule;
	gsk_path_builder_add_rect(builder, &huge);
	gsk_path_builder_add_path(builder, _PTR(path_ptr));
	mask_path = gsk_path_builder_free_to_path(builder);
	gtk_snapshot_push_mask(snapshot, GSK_MASK_MODE_ALPHA);
	gtk_snapshot_append_fill(snapshot, mask_path, GSK_FILL_RULE_EVEN_ODD, &(GdkRGBA){1, 1, 1, 1});
	gsk_path_unref(mask_path);
}
