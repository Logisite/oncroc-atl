#include <glib.h>
#include <gsk/gsk.h>
#include <gtk/gtk.h>

#include "../defines.h"
#include "AndroidPaint.h"
#include "pango/pango-font.h"

#include "../generated_headers/android_graphics_Paint.h"

JNIEXPORT jlong JNICALL Java_android_graphics_Paint_native_1create(JNIEnv *env, jclass clazz)
{
	struct AndroidPaint *paint = g_new0(struct AndroidPaint, 1);
	paint->color.alpha = 1.f;
	paint->gsk_stroke = gsk_stroke_new(1);
	paint->font = pango_font_description_new();
	paint->is_fill = true;
	return _INTPTR(paint);
}

JNIEXPORT jlong JNICALL Java_android_graphics_Paint_native_1clone(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	struct AndroidPaint *clone = g_memdup2(paint, sizeof(struct AndroidPaint));
	clone->gsk_stroke = gsk_stroke_copy(paint->gsk_stroke);
	clone->font = pango_font_description_copy(paint->font);
	return _INTPTR(clone);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1recycle(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	gsk_stroke_free(paint->gsk_stroke);
	pango_font_description_free(paint->font);
	g_free(paint);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1color(JNIEnv *env, jclass clazz, jlong paint_ptr, jint color)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	paint->color.red = ((color >> 16) & 0xFF) / 255.f;
	paint->color.green = ((color >> 8) & 0xFF) / 255.f;
	paint->color.blue = ((color >> 0) & 0xFF) / 255.f;
	paint->color.alpha = ((color >> 24) & 0xFF) / 255.f;
}

JNIEXPORT jint JNICALL Java_android_graphics_Paint_native_1get_1color(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	return ((int)(paint->color.red * 0xFF) << 16) + ((int)(paint->color.green * 0xFF) << 8) + ((int)(paint->color.blue * 0xFF) << 0) + ((int)(paint->color.alpha * 0xFF) << 24);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1alpha(JNIEnv *env, jclass clazz, jlong paint_ptr, jint alpha)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	paint->color.alpha = (alpha & 0xFF) / 255.f;
}

JNIEXPORT int JNICALL Java_android_graphics_Paint_native_1get_1alpha(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	return (int)(paint->color.alpha * 0xFF);
}

#define STYLE_FILL            0
#define STYLE_STROKE          1
#define STYLE_FILL_AND_STROKE 2

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1style(JNIEnv *env, jclass clazz, jlong paint_ptr, jint style)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	paint->is_fill = style == STYLE_FILL || style == STYLE_FILL_AND_STROKE;
	paint->is_stroke = style == STYLE_STROKE || style == STYLE_FILL_AND_STROKE;
}

JNIEXPORT jint JNICALL Java_android_graphics_Paint_native_1get_1style(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	if (paint->is_fill && paint->is_stroke)
		return STYLE_FILL_AND_STROKE;
	else if (paint->is_fill)
		return STYLE_FILL;
	else
		return STYLE_STROKE;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1stroke_1width(JNIEnv *env, jclass clazz, jlong paint_ptr, jfloat width)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	/* TODO: width of 0 means "single pixel width, no matter what",
	 * meanwile width of 1 should care about scaling;
	 * The problem is, 0 is not a valid value for gsk_stroke_set_line_width,
	 * so at least change it to 1 for now */
	if (width == 0)
		width = 1;
	gsk_stroke_set_line_width(paint->gsk_stroke, width);
}

JNIEXPORT jfloat JNICALL Java_android_graphics_Paint_native_1get_1stroke_1width(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	return gsk_stroke_get_line_width(paint->gsk_stroke);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1stroke_1cap(JNIEnv *env, jclass clazz, jlong paint_ptr, jint cap)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	gsk_stroke_set_line_cap(paint->gsk_stroke, cap);
}

JNIEXPORT jint JNICALL Java_android_graphics_Paint_native_1get_1stroke_1cap(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	return gsk_stroke_get_line_cap(paint->gsk_stroke);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1stroke_1join(JNIEnv *env, jclass clazz, jlong paint_ptr, jint join)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	gsk_stroke_set_line_join(paint->gsk_stroke, join);
}

JNIEXPORT jint JNICALL Java_android_graphics_Paint_native_1get_1stroke_1join(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	return gsk_stroke_get_line_join(paint->gsk_stroke);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1text_1size(JNIEnv *env, jclass clazz, jlong paint_ptr, jfloat size)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	pango_font_description_set_absolute_size(paint->font, roundf(size * PANGO_SCALE));
}

JNIEXPORT jfloat JNICALL Java_android_graphics_Paint_native_1get_1text_1size(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	return (jfloat)pango_font_description_get_size(paint->font) / PANGO_SCALE;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1color_1filter(JNIEnv *env, jclass clazz, jlong paint_ptr, jint mode, jint color)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	float r = ((color >> 16) & 0xFF) / 255.f;
	float g = ((color >> 8) & 0xFF) / 255.f;
	float b = ((color >> 0) & 0xFF) / 255.f;
	float a = ((color >> 24) & 0xFF) / 255.f;
	if (mode == 5 /* PorterDuff.Mode.SRC_IN */) {
		/* Exact SRC_IN for a source-only color matrix:
		 * rgb = tint.rgb * src.a, alpha = tint.a * src.a.
		 * graphene_matrix_init_from_float takes column-major values,
		 * so the tint sits in the last column (the alpha column). */
		graphene_matrix_init_from_float(&paint->color_matrix, (float[]){
			0, 0, 0, 0,
			0, 0, 0, 0,
			0, 0, 0, 0,
			r, g, b, a,
		});
		graphene_vec4_init(&paint->color_offset, 0, 0, 0, 0);
		paint->use_color_filter = TRUE;
		return;
	}
	/* Other modes are not yet expressible as a source-only matrix;
	 * keep the previous approximation. */
	/* clang-format off */
	graphene_matrix_init_from_float(&paint->color_matrix, (float[]){
		0, 0, 0, 0,
		0, 0, 0, 0,
		0, 0, 0, 0,
		0, 0, 0, a,
	});
	/* clang-format on */
	graphene_vec4_init(&paint->color_offset, r, g, b, 0);
	paint->use_color_filter = mode != -1;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1color_1matrix(JNIEnv *env, jclass clazz, jlong paint_ptr, jfloatArray matrix_array)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	jfloat *m = (*env)->GetFloatArrayElements(env, matrix_array, NULL);

	/* Android's ColorMatrix is 4x5 with the fifth column in 0..255
	 * units; GSK's color matrix is 4x4 plus a normalized offset.
	 * graphene_matrix_init_from_float takes column-major values, so
	 * Android's row-major linear part is transposed into it:
	 * arr[col * 4 + row] = m[row * 5 + col]. */
	graphene_matrix_init_from_float(&paint->color_matrix, (float[]){
		m[0], m[5], m[10], m[15],
		m[1], m[6], m[11], m[16],
		m[2], m[7], m[12], m[17],
		m[3], m[8], m[13], m[18],
	});
	graphene_vec4_init(&paint->color_offset, m[4] / 255.f, m[9] / 255.f, m[14] / 255.f, m[19] / 255.f);
	paint->use_color_filter = true;
	(*env)->ReleaseFloatArrayElements(env, matrix_array, m, JNI_ABORT);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1dash(JNIEnv *env, jclass clazz, jlong paint_ptr, jfloatArray intervals_array, jfloat phase)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	jsize count = (*env)->GetArrayLength(env, intervals_array);
	jfloat *intervals = (*env)->GetFloatArrayElements(env, intervals_array, NULL);

	gsk_stroke_set_dash(paint->gsk_stroke, intervals, count);
	gsk_stroke_set_dash_offset(paint->gsk_stroke, phase);
	(*env)->ReleaseFloatArrayElements(env, intervals_array, intervals, JNI_ABORT);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1clear_1dash(JNIEnv *env, jclass clazz, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);

	gsk_stroke_set_dash(paint->gsk_stroke, NULL, 0);
	gsk_stroke_set_dash_offset(paint->gsk_stroke, 0);
}

extern GtkWidget *window;

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1get_1text_1bounds(JNIEnv *env, jclass clazz, jlong paint_ptr, jstring text_ptr, jobject bounds)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	PangoLayout *layout = pango_layout_new(gtk_widget_get_pango_context(window));
	pango_layout_set_font_description(layout, paint->font);
	const char *str = (*env)->GetStringUTFChars(env, text_ptr, NULL);
	pango_layout_set_text(layout, str, -1);
	(*env)->ReleaseStringUTFChars(env, text_ptr, str);
	PangoRectangle rect;
	pango_layout_get_pixel_extents(layout, NULL, &rect);
	rect.y -= (float)pango_layout_get_baseline(layout) / PANGO_SCALE;
	if (paint->alignment == PANGO_ALIGN_CENTER)
		rect.x -= rect.width / 2.f;
	else if (paint->alignment == PANGO_ALIGN_RIGHT)
		rect.x -= rect.width;
	_SET_INT_FIELD(bounds, "left", rect.x);
	_SET_INT_FIELD(bounds, "top", rect.y);
	_SET_INT_FIELD(bounds, "right", rect.x + rect.width);
	_SET_INT_FIELD(bounds, "bottom", rect.y + rect.height);
	g_object_unref(layout);
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1set_1text_1align(JNIEnv *env, jclass clazz, jlong paint_ptr, jint align)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	paint->alignment = align;
}

JNIEXPORT jfloat JNICALL Java_android_graphics_Paint_native_1get_1font_1metrics(JNIEnv *env, jclass clazz, jlong paint_ptr, jobject metrics)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	PangoContext *context = gtk_widget_get_pango_context(window);
	PangoFontMetrics *font_metrics = pango_context_get_metrics(context, paint->font, NULL);
	float height = (float)pango_font_metrics_get_height(font_metrics) / PANGO_SCALE;
	if (metrics) {
		float ascent = (float)pango_font_metrics_get_ascent(font_metrics) / PANGO_SCALE;
		float descent = (float)pango_font_metrics_get_descent(font_metrics) / PANGO_SCALE;
		_SET_FLOAT_FIELD(metrics, "top", -ascent);
		_SET_FLOAT_FIELD(metrics, "ascent", -ascent);
		_SET_FLOAT_FIELD(metrics, "descent", descent);
		_SET_FLOAT_FIELD(metrics, "bottom", descent);
		_SET_FLOAT_FIELD(metrics, "leading", height - ascent - descent);
	}
	pango_font_metrics_unref(font_metrics);
	return height;
}

JNIEXPORT jint JNICALL Java_android_graphics_Paint_native_1get_1font_1metrics_1int(JNIEnv *env, jclass clazz, jlong paint_ptr, jobject metrics)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);
	PangoContext *context = gtk_widget_get_pango_context(window);
	PangoFontMetrics *font_metrics = pango_context_get_metrics(context, paint->font, NULL);
	int height = ceil((float)pango_font_metrics_get_height(font_metrics) / PANGO_SCALE);
	if (metrics) {
		int ascent = ceil((float)pango_font_metrics_get_ascent(font_metrics) / PANGO_SCALE);
		int descent = ceil((float)pango_font_metrics_get_descent(font_metrics) / PANGO_SCALE);
		_SET_INT_FIELD(metrics, "top", -ascent);
		_SET_INT_FIELD(metrics, "ascent", -ascent);
		_SET_INT_FIELD(metrics, "descent", descent);
		_SET_INT_FIELD(metrics, "bottom", descent);
		_SET_INT_FIELD(metrics, "leading", height - ascent - descent);
	}
	pango_font_metrics_unref(font_metrics);
	return height;
}

static void set_gradient_colors(struct AndroidPaint *paint, JNIEnv *env, jintArray colors, jfloatArray positions)
{
	jsize count = colors ? (*env)->GetArrayLength(env, colors) : 0;
	jsize i;

	free(paint->grad_colors);
	free(paint->grad_positions);
	paint->grad_colors = NULL;
	paint->grad_positions = NULL;
	paint->grad_count = 0;
	paint->has_gradient = FALSE;
	if (count <= 0)
		return;
	paint->grad_colors = malloc(count * sizeof(GdkRGBA));
	{
		jint *color_data = (*env)->GetIntArrayElements(env, colors, NULL);

		for (i = 0; i < count; i++) {
			jint c = color_data[i];

			paint->grad_colors[i] = (GdkRGBA){
				((c >> 16) & 0xff) / 255.0f,
				((c >> 8) & 0xff) / 255.0f,
				(c & 0xff) / 255.0f,
				((c >> 24) & 0xff) / 255.0f};
		}
		(*env)->ReleaseIntArrayElements(env, colors, color_data, 0);
	}
	if (positions && (*env)->GetArrayLength(env, positions) == count) {
		paint->grad_positions = malloc(count * sizeof(float));
		(*env)->GetFloatArrayRegion(env, positions, 0, count, paint->grad_positions);
	}
	paint->grad_count = (int)count;
	paint->has_gradient = TRUE;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1setLinearGradient(JNIEnv *env, jobject this, jlong paint_ptr, jfloat x0, jfloat y0, jfloat x1, jfloat y1, jintArray colors, jfloatArray positions, jint repeat_kind)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);

	set_gradient_colors(paint, env, colors, positions);
	paint->grad_type = ANDROID_GRADIENT_LINEAR;
	paint->grad_x0 = x0;
	paint->grad_y0 = y0;
	paint->grad_x1 = x1;
	paint->grad_y1 = y1;
	paint->grad_repeat = (int)repeat_kind;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1setRadialGradient(JNIEnv *env, jobject this, jlong paint_ptr, jfloat cx, jfloat cy, jfloat radius, jintArray colors, jfloatArray positions, jint repeat_kind)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);

	set_gradient_colors(paint, env, colors, positions);
	paint->grad_type = ANDROID_GRADIENT_RADIAL;
	paint->grad_cx = cx;
	paint->grad_cy = cy;
	paint->grad_radius = radius;
	paint->grad_repeat = (int)repeat_kind;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1setSweepGradient(JNIEnv *env, jobject this, jlong paint_ptr, jfloat cx, jfloat cy, jintArray colors, jfloatArray positions)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);

	set_gradient_colors(paint, env, colors, positions);
	paint->grad_type = ANDROID_GRADIENT_SWEEP;
	paint->grad_cx = cx;
	paint->grad_cy = cy;
	paint->grad_repeat = 0;
}

JNIEXPORT void JNICALL Java_android_graphics_Paint_native_1clearGradient(JNIEnv *env, jobject this, jlong paint_ptr)
{
	struct AndroidPaint *paint = _PTR(paint_ptr);

	(void)env;
	(void)this;
	free(paint->grad_colors);
	free(paint->grad_positions);
	paint->grad_colors = NULL;
	paint->grad_positions = NULL;
	paint->grad_count = 0;
	paint->has_gradient = FALSE;
}
