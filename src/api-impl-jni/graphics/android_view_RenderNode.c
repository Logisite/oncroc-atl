#include <gsk/gsk.h>
#include <gtk/gtk.h>

#include "../defines.h"

#include "../generated_headers/android_view_RenderNode.h"

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeCreateSnapshot(JNIEnv *env, jobject this)
{
	return _INTPTR(gtk_snapshot_new());
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeCreateNode(JNIEnv *env, jobject this, jlong snapshot_ptr)
{
	GskRenderNode *node = gtk_snapshot_free_to_node(GTK_SNAPSHOT(_PTR(snapshot_ptr)));
	if (!node)
		node = gsk_container_node_new(NULL, 0);
	return _INTPTR(node);
}

static GskRenderNode *patch_node(GskRenderNode *node, GskRenderNode *old_child, GskRenderNode *new_child)
{
	if (node == old_child)
		return gsk_render_node_ref(new_child);
	GskRenderNode *new_node;
	GskRenderNodeType type = gsk_render_node_get_node_type(node);
	switch (type) {
		case GSK_CONTAINER_NODE: {
			guint n_children = gsk_container_node_get_n_children(node);
			GskRenderNode *children[n_children];
			gboolean modified = FALSE;
			for (guint i = 0; i < n_children; i++) {
				children[i] = patch_node(gsk_container_node_get_child(node, i), old_child, new_child);
				modified |= children[i] != gsk_container_node_get_child(node, i);
			}
			if (modified)
				new_node = gsk_container_node_new(children, n_children);
			else
				new_node = gsk_render_node_ref(node);
			for (guint i = 0; i < n_children; i++)
				gsk_render_node_unref(children[i]);
			break;
		}
		case GSK_TRANSFORM_NODE: {
			GskRenderNode *child = patch_node(gsk_transform_node_get_child(node), old_child, new_child);
			if (child != gsk_transform_node_get_child(node))
				new_node = gsk_transform_node_new(child, gsk_transform_node_get_transform(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			break;
		}
		case GSK_CLIP_NODE: {
			GskRenderNode *child = patch_node(gsk_clip_node_get_child(node), old_child, new_child);
			if (child != gsk_clip_node_get_child(node))
				new_node = gsk_clip_node_new(child, gsk_clip_node_get_clip(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			break;
		}
		case GSK_OPACITY_NODE: {
			GskRenderNode *child = patch_node(gsk_opacity_node_get_child(node), old_child, new_child);
			if (child != gsk_opacity_node_get_child(node))
				new_node = gsk_opacity_node_new(child, gsk_opacity_node_get_opacity(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			break;
		}
		case GSK_ROUNDED_CLIP_NODE: {
			GskRenderNode *child = patch_node(gsk_rounded_clip_node_get_child(node), old_child, new_child);
			if (child != gsk_rounded_clip_node_get_child(node))
				new_node = gsk_rounded_clip_node_new(child, gsk_rounded_clip_node_get_clip(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			break;
		}
		case GSK_FILL_NODE: {
			GskRenderNode *child = patch_node(gsk_fill_node_get_child(node), old_child, new_child);
			if (child != gsk_fill_node_get_child(node))
				new_node = gsk_fill_node_new(child, gsk_fill_node_get_path(node), gsk_fill_node_get_fill_rule(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			break;
		}
		case GSK_COLOR_MATRIX_NODE: {
			GskRenderNode *child = patch_node(gsk_color_matrix_node_get_child(node), old_child, new_child);
			if (child != gsk_color_matrix_node_get_child(node))
				new_node = gsk_color_matrix_node_new(child,
					gsk_color_matrix_node_get_color_matrix(node),
					gsk_color_matrix_node_get_color_offset(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			break;
		}
		case GSK_SHADOW_NODE: {
			GskRenderNode *child = patch_node(gsk_shadow_node_get_child(node), old_child, new_child);
			if (child != gsk_shadow_node_get_child(node)) {
				gsize n = gsk_shadow_node_get_n_shadows(node);
				GskShadow shadows[n];
				for (gsize i = 0; i < n; i++)
					shadows[i] = *gsk_shadow_node_get_shadow(node, i);
				new_node = gsk_shadow_node_new(child, shadows, n);
			} else {
				new_node = gsk_render_node_ref(node);
			}
			gsk_render_node_unref(child);
			break;
		}
		case GSK_MASK_NODE: {
			GskRenderNode *source = patch_node(gsk_mask_node_get_source(node), old_child, new_child);
			GskRenderNode *mask = patch_node(gsk_mask_node_get_mask(node), old_child, new_child);
			if (source != gsk_mask_node_get_source(node) || mask != gsk_mask_node_get_mask(node))
				new_node = gsk_mask_node_new(source, mask, gsk_mask_node_get_mask_mode(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(source);
			gsk_render_node_unref(mask);
			break;
		}
		case GSK_BLEND_NODE: {
			GskRenderNode *bottom = patch_node(gsk_blend_node_get_bottom_child(node), old_child, new_child);
			GskRenderNode *top = patch_node(gsk_blend_node_get_top_child(node), old_child, new_child);
			if (bottom != gsk_blend_node_get_bottom_child(node) || top != gsk_blend_node_get_top_child(node))
				new_node = gsk_blend_node_new(bottom, top, gsk_blend_node_get_blend_mode(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(bottom);
			gsk_render_node_unref(top);
			break;
		}
		case GSK_COMPOSITE_NODE: {
			GskRenderNode *child = patch_node(gsk_composite_node_get_child(node), old_child, new_child);
			GskRenderNode *mask = patch_node(gsk_composite_node_get_mask(node), old_child, new_child);
			if (child != gsk_composite_node_get_child(node) || mask != gsk_composite_node_get_mask(node))
				new_node = gsk_composite_node_new(child, mask, gsk_composite_node_get_operator(node));
			else
				new_node = gsk_render_node_ref(node);
			gsk_render_node_unref(child);
			gsk_render_node_unref(mask);
			break;
		}
		default:
			new_node = gsk_render_node_ref(node);
	}
	return new_node;
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativePatchNode(JNIEnv *env, jobject this, jlong node_ptr, jlong old_child_ptr, jlong new_child_ptr)
{
	GskRenderNode *old_node = _PTR(node_ptr);
	GskRenderNode *new_node = patch_node(old_node, _PTR(old_child_ptr), _PTR(new_child_ptr));
	gsk_render_node_unref(old_node);
	return _INTPTR(new_node);
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeTransform(JNIEnv *env, jobject this, jlong node_ptr, jfloat scale_x, jfloat scale_y, jfloat translate_x, jfloat translate_y, jfloat rotate, jfloat pivot_x, jfloat pivot_y)
{
	GskRenderNode *node = _PTR(node_ptr);
	GskTransform *transform = NULL;
	GskRenderNode *transformed_node;
	transform = gsk_transform_translate(transform, &GRAPHENE_POINT_INIT(-pivot_x, -pivot_y));
	transform = gsk_transform_scale(transform, scale_x, scale_y);
	transform = gsk_transform_rotate(transform, rotate);
	transform = gsk_transform_translate(transform, &GRAPHENE_POINT_INIT(translate_x + pivot_x, translate_y + pivot_y));
	if (transform) {
		transformed_node = gsk_transform_node_new(node, transform);
		gsk_transform_unref(transform);
	} else {
		transformed_node = gsk_render_node_ref(node);
	}
	return _INTPTR(transformed_node);
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeClip(JNIEnv *env, jobject this, jlong node_ptr, jfloat left, jfloat top, jfloat right, jfloat bottom)
{
	GskRenderNode *node = _PTR(node_ptr);
	GskRenderNode *clipped_node = gsk_clip_node_new(node, &GRAPHENE_RECT_INIT(left, top, right - left, bottom - top));
	gsk_render_node_unref(node);
	return _INTPTR(clipped_node);
}

JNIEXPORT void JNICALL Java_android_view_RenderNode_nativeUnref(JNIEnv *env, jobject this, jlong node_ptr)
{
	if (node_ptr != 0)
		gsk_render_node_unref(_PTR(node_ptr));
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeAddStubNode(JNIEnv *env, jobject this, jlong snapshot_ptr)
{
	GtkSnapshot *snapshot = _PTR(snapshot_ptr);
	GdkRGBA rgba = {
		.red = 0.f,
		.green = 0.f,
		.blue = 0.f,
		.alpha = 0.f,
	};
	GskRenderNode *stub_node = gsk_color_node_new(&rgba, &GRAPHENE_RECT_INIT(0.0f, 0.0f, 0.0f, 0.0f));
	gtk_snapshot_append_node(snapshot, stub_node);
	gsk_render_node_unref(stub_node);
	return _INTPTR(stub_node);
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeCreateEmpyNode(JNIEnv *env, jobject this)
{
	return _INTPTR(gsk_container_node_new(NULL, 0));
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeRef(JNIEnv *env, jobject this, jlong node_ptr)
{
	(void)env;
	(void)this;
	return _INTPTR(gsk_render_node_ref(_PTR(node_ptr)));
}

static GskPath *rounded_rect_path(float left, float top, float right, float bottom, float radius)
{
	GskPathBuilder *builder = gsk_path_builder_new();
	GskRoundedRect rounded = GSK_ROUNDED_RECT_INIT(left, top, right - left, bottom - top);
	int i;

	for (i = 0; i < 4; i++) {
		rounded.corner[i].width = radius;
		rounded.corner[i].height = radius;
	}
	gsk_path_builder_add_rounded_rect(builder, &rounded);
	return gsk_path_builder_free_to_path(builder);
}

static float shadow_alpha(float elevation)
{
	float alpha = 0.16f + elevation * 0.01f;

	return alpha > 0.35f ? 0.35f : alpha;
}

/* Rounded-rect outline clip via an alpha mask: GSK clip
 * nodes are rectangle-only, so the outline path becomes
 * the mask and the child is masked by it. Consumes the
 * caller's node reference (same convention as nativeClip). */
JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeClipOutline(JNIEnv *env, jobject this, jlong node_ptr, jfloat left, jfloat top, jfloat right, jfloat bottom, jfloat radius)
{
	GskRenderNode *node = _PTR(node_ptr);
	GskPath *path = rounded_rect_path(left, top, right - left, bottom - top, radius);
	graphene_rect_t bounds = GRAPHENE_RECT_INIT(left, top, right - left, bottom - top);
	GskRenderNode *white = gsk_color_node_new(&(GdkRGBA){1, 1, 1, 1}, &bounds);
	GskRenderNode *mask = gsk_fill_node_new(white, path, GSK_FILL_RULE_WINDING);
	GskRenderNode *clipped = gsk_mask_node_new(node, mask, GSK_MASK_MODE_ALPHA);

	gsk_render_node_unref(white);

	(void)env;
	(void)this;
	gsk_path_unref(path);
	gsk_render_node_unref(mask);
	gsk_render_node_unref(node);
	return _INTPTR(clipped);
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeClipPathNode(JNIEnv *env, jobject this, jlong node_ptr, jlong path_ptr, jint fill_rule)
{
	GskRenderNode *node = _PTR(node_ptr);
	graphene_rect_t bounds;

	gsk_path_get_bounds(_PTR(path_ptr), &bounds);
	GskRenderNode *white = gsk_color_node_new(&(GdkRGBA){1, 1, 1, 1}, &bounds);
	GskRenderNode *mask = gsk_fill_node_new(white, _PTR(path_ptr), (GskFillRule)fill_rule);
	GskRenderNode *clipped = gsk_mask_node_new(node, mask, GSK_MASK_MODE_ALPHA);

	gsk_render_node_unref(white);

	(void)env;
	(void)this;
	gsk_render_node_unref(mask);
	gsk_render_node_unref(node);
	return _INTPTR(clipped);
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeOpacity(JNIEnv *env, jobject this, jlong node_ptr, jfloat alpha)
{
	GskRenderNode *node = _PTR(node_ptr);
	GskRenderNode *opacity_node = gsk_opacity_node_new(node, alpha);

	(void)env;
	(void)this;
	gsk_render_node_unref(node);
	return _INTPTR(opacity_node);
}

static GdkRGBA shadow_color(jint argb, float alpha_mul)
{
	GdkRGBA color = {
		.red = ((argb >> 16) & 0xFF) / 255.f,
		.green = ((argb >> 8) & 0xFF) / 255.f,
		.blue = (argb & 0xFF) / 255.f,
		.alpha = ((argb >> 24) & 0xFF) / 255.f * alpha_mul,
	};
	return color;
}

/* Elevation shadow: ambient (centered, wider) plus spot (directional),
 * mirroring Android's two-shadow model. The z-lighting curve is still
 * heuristic; the colors are the app's real shadow colors. */
JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeShadowedRoundRect(JNIEnv *env, jobject this, jlong node_ptr, jfloat left, jfloat top, jfloat right, jfloat bottom, jfloat radius, jfloat elevation, jint spot_color, jint ambient_color)
{
	GskRenderNode *node = _PTR(node_ptr);
	GskRoundedRect rounded = GSK_ROUNDED_RECT_INIT(left, top, right - left, bottom - top);
	GdkRGBA spot = shadow_color(spot_color, shadow_alpha(elevation));
	GdkRGBA ambient = shadow_color(ambient_color, shadow_alpha(elevation) * 0.5f);
	GskRenderNode *children[3];
	GskRenderNode *container;
	int i;

	(void)env;
	(void)this;
	for (i = 0; i < 4; i++) {
		rounded.corner[i].width = radius;
		rounded.corner[i].height = radius;
	}
	children[0] = gsk_outset_shadow_node_new(&rounded, &ambient, 0.0f, 0.0f, 0.0f, elevation * 1.5f + 1.0f);
	children[1] = gsk_outset_shadow_node_new(&rounded, &spot, 0.0f, elevation * 0.5f, 0.0f, elevation * 0.75f + 1.0f);
	children[2] = node;
	container = gsk_container_node_new(children, 3);
	gsk_render_node_unref(children[0]);
	gsk_render_node_unref(children[1]);
	gsk_render_node_unref(node);
	return _INTPTR(container);
}

JNIEXPORT jlong JNICALL Java_android_view_RenderNode_nativeShadowedPath(JNIEnv *env, jobject this, jlong node_ptr, jlong path_ptr, jint fill_rule, jfloat elevation, jint spot_color, jint ambient_color)
{
	GskRenderNode *node = _PTR(node_ptr);
	GskShadow shadows[2];
	GskRenderNode *shadowed;

	(void)env;
	(void)this;
	(void)path_ptr;
	(void)fill_rule;
	shadows[0].color = shadow_color(ambient_color, shadow_alpha(elevation) * 0.5f);
	shadows[0].dx = 0.0f;
	shadows[0].dy = 0.0f;
	shadows[0].radius = elevation * 1.5f + 1.0f;
	shadows[1].color = shadow_color(spot_color, shadow_alpha(elevation));
	shadows[1].dx = 0.0f;
	shadows[1].dy = elevation * 0.5f;
	shadows[1].radius = elevation * 0.75f + 1.0f;
	shadowed = gsk_shadow_node_new(node, shadows, 2);
	gsk_render_node_unref(node);
	return _INTPTR(shadowed);
}
