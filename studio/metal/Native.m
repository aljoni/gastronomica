// Gastronomica Studio. Copyright 2026 Alex Nicholson. Apache License 2.0.
// Objective-C ARC, Apple Silicon. See Finish.md for the Java/Metal boundary.
#import <Foundation/Foundation.h>
#import <Metal/Metal.h>
#include <jni.h>
#include <math.h>
#include <string.h>

@interface GKBackend : NSObject {
    id<MTLDevice> device;
    id<MTLCommandQueue> queue;
    id<MTLRenderPipelineState> picture, sun;
    id<MTLDepthStencilState> zTest;
    id<MTLBuffer> mesh;
    NSUInteger count;
    id<MTLTexture> colors, labels, depth, shadow;
    BOOL shadowReady;
}
- (NSString *)start:(NSString *)source;
- (BOOL)draw:(const void *)data vertices:(NSUInteger)vertices params:(const float *)q
       width:(NSUInteger)width height:(NSUInteger)height;
- (void)readColors:(void *)argb ids:(void *)ids;
@end

@implementation GKBackend
- (NSString *)start:(NSString *)source {
    device = MTLCreateSystemDefaultDevice();
    if (!device) return @"No Metal device";
    queue = [device newCommandQueue];
    if (!queue) return @"No Metal command queue";
    NSError *error = nil;
    id<MTLLibrary> library = [device newLibraryWithSource:source options:nil error:&error];
    if (!library) return error.localizedDescription ?: @"Metal library creation failed";
    MTLRenderPipelineDescriptor *desc = [MTLRenderPipelineDescriptor new];
    desc.label = @"Gastronomica material and station ID";
    desc.vertexFunction = [library newFunctionWithName:@"gkVertex"];
    desc.fragmentFunction = [library newFunctionWithName:@"gkFragment"];
    if (!desc.vertexFunction || !desc.fragmentFunction) return @"Missing Metal picture entry points";
    desc.colorAttachments[0].pixelFormat = MTLPixelFormatBGRA8Unorm;
    desc.colorAttachments[1].pixelFormat = MTLPixelFormatR8Uint;
    desc.depthAttachmentPixelFormat = MTLPixelFormatDepth32Float;
    picture = [device newRenderPipelineStateWithDescriptor:desc error:&error];
    if (!picture) return error.localizedDescription ?: @"Material pipeline failed";
    desc = [MTLRenderPipelineDescriptor new];
    desc.label = @"Gastronomica daylight depth";
    desc.vertexFunction = [library newFunctionWithName:@"gkShadow"];
    if (!desc.vertexFunction) return @"Missing Metal shadow entry point";
    desc.depthAttachmentPixelFormat = MTLPixelFormatDepth32Float;
    sun = [device newRenderPipelineStateWithDescriptor:desc error:&error];
    if (!sun) return error.localizedDescription ?: @"Shadow pipeline failed";
    MTLDepthStencilDescriptor *z = [MTLDepthStencilDescriptor new];
    z.depthCompareFunction = MTLCompareFunctionLessEqual;
    z.depthWriteEnabled = YES;
    zTest = [device newDepthStencilStateWithDescriptor:z];
    if (!zTest) return @"Depth test setup failed";
    return [@"OK " stringByAppendingString:device.name];
}

- (id<MTLTexture>)target:(MTLPixelFormat)format width:(NSUInteger)width
                  height:(NSUInteger)height read:(BOOL)read {
    MTLTextureDescriptor *t = [MTLTextureDescriptor texture2DDescriptorWithPixelFormat:format
                                      width:width height:height mipmapped:NO];
    t.storageMode = format == MTLPixelFormatDepth32Float ? MTLStorageModePrivate : MTLStorageModeShared;
    t.usage = MTLTextureUsageRenderTarget | (read ? MTLTextureUsageShaderRead : 0);
    return [device newTextureWithDescriptor:t];
}

- (BOOL)draw:(const void *)data vertices:(NSUInteger)vertices params:(const float *)q
       width:(NSUInteger)width height:(NSUInteger)height {
    NSUInteger bytes = vertices * 12 * sizeof(float);
    if (data) {
        if (mesh.length < bytes) {
            id<MTLBuffer> larger = [device newBufferWithLength:bytes options:MTLResourceStorageModeShared];
            if (!larger) return NO;
            mesh = larger;
        }
        memcpy(mesh.contents, data, bytes);
        count = vertices;
        shadowReady = NO;
    } else if (!mesh || count != vertices) return NO;
    if (!colors || !depth || !labels || width != colors.width || height != colors.height) {
        colors = [self target:MTLPixelFormatBGRA8Unorm width:width height:height read:NO];
        labels = [self target:MTLPixelFormatR8Uint width:width height:height read:NO];
        depth = [self target:MTLPixelFormatDepth32Float width:width height:height read:NO];
        if (!colors || !labels || !depth) return NO;
    }
    // An unused dummy depth texture keeps the fragment binding valid with shadows off.
    NSUInteger size = q[15] > 1.5f ? 4096 : q[15] >= .5f ? 2048 : 1;
    if (!shadow || shadow.width != size) {
        shadow = [self target:MTLPixelFormatDepth32Float width:size height:size read:YES];
        shadowReady = NO;
        if (!shadow) return NO;
    }
    id<MTLCommandBuffer> cmd = [queue commandBuffer];
    if (!cmd) return NO;
    if (!shadowReady && size > 1) {
        MTLRenderPassDescriptor *pass = [MTLRenderPassDescriptor renderPassDescriptor];
        pass.depthAttachment.texture = shadow;
        pass.depthAttachment.loadAction = MTLLoadActionClear;
        pass.depthAttachment.clearDepth = 1;
        pass.depthAttachment.storeAction = MTLStoreActionStore;
        id<MTLRenderCommandEncoder> enc = [cmd renderCommandEncoderWithDescriptor:pass];
        if (!enc) return NO;
        [enc setRenderPipelineState:sun];
        [enc setDepthStencilState:zTest];
        [enc setCullMode:MTLCullModeNone];
        [enc setDepthBias:.00002f slopeScale:.65f clamp:.00027f];
        [enc setVertexBuffer:mesh offset:0 atIndex:0];
        [enc drawPrimitives:MTLPrimitiveTypeTriangle vertexStart:0 vertexCount:vertices];
        [enc endEncoding];
    }
    MTLRenderPassDescriptor *pass = [MTLRenderPassDescriptor renderPassDescriptor];
    pass.colorAttachments[0].texture = colors;
    pass.colorAttachments[0].clearColor = MTLClearColorMake(.89,.91,.92,1);
    pass.colorAttachments[1].texture = labels;
    pass.colorAttachments[1].clearColor = MTLClearColorMake(0,0,0,0);
    for (NSUInteger i = 0; i < 2; i++) {
        pass.colorAttachments[i].loadAction = MTLLoadActionClear;
        pass.colorAttachments[i].storeAction = MTLStoreActionStore;
    }
    pass.depthAttachment.texture = depth;
    pass.depthAttachment.loadAction = MTLLoadActionClear;
    pass.depthAttachment.clearDepth = 1;
    pass.depthAttachment.storeAction = MTLStoreActionDontCare;
    float uniforms[22];
    memcpy(uniforms, q, 20*sizeof(float));
    uniforms[20] = (float)width;
    uniforms[21] = (float)height;
    id<MTLRenderCommandEncoder> enc = [cmd renderCommandEncoderWithDescriptor:pass];
    if (!enc) return NO;
    [enc setRenderPipelineState:picture];
    [enc setDepthStencilState:zTest];
    [enc setCullMode:MTLCullModeNone];
    [enc setVertexBuffer:mesh offset:0 atIndex:0];
    [enc setVertexBytes:uniforms length:sizeof(uniforms) atIndex:1];
    [enc setFragmentBytes:uniforms length:sizeof(uniforms) atIndex:1];
    [enc setFragmentTexture:shadow atIndex:0];
    [enc drawPrimitives:MTLPrimitiveTypeTriangle vertexStart:0 vertexCount:vertices];
    [enc endEncoding];
    [cmd commit];
    [cmd waitUntilCompleted];
    shadowReady = cmd.status == MTLCommandBufferStatusCompleted;
    return shadowReady;
}

- (void)readColors:(void *)argb ids:(void *)ids {
    MTLRegion region = MTLRegionMake2D(0,0,colors.width,colors.height);
    // Apple Silicon shares texture storage. Little-endian BGRA bytes read as Java ARGB.
    [colors getBytes:argb bytesPerRow:4*colors.width fromRegion:region mipmapLevel:0];
    [labels getBytes:ids bytesPerRow:labels.width fromRegion:region mipmapLevel:0];
}
@end

static GKBackend *backend;

JNIEXPORT jstring JNICALL Java_org_gastronomica_studio_NativeView_start
(JNIEnv *env, jclass type, jstring source) {
    (void)type;
    @autoreleasepool {
        @synchronized([GKBackend class]) {
            @try {
                if (!source) return (*env)->NewStringUTF(env,"Missing Metal source");
                jsize length = (*env)->GetStringLength(env,source);
                const jchar *chars = (*env)->GetStringChars(env,source,NULL);
                if (!chars) return NULL;
                NSString *text = [[NSString alloc] initWithCharacters:chars length:(NSUInteger)length];
                (*env)->ReleaseStringChars(env,source,chars);
                GKBackend *candidate = [GKBackend new];
                NSString *result = [candidate start:text];
                if ([result hasPrefix:@"OK "]) backend = candidate;
                return (*env)->NewStringUTF(env,result.UTF8String);
            } @catch (NSException *error) {
                return (*env)->NewStringUTF(env,error.reason.UTF8String ?: "Metal exception");
            }
        }
    }
}

JNIEXPORT jboolean JNICALL Java_org_gastronomica_studio_NativeView_draw
(JNIEnv *env, jclass type, jobject packed, jint vertices, jfloatArray parameters,
 jint width, jint height, jintArray argb, jbyteArray ids) {
    (void)type;
    @autoreleasepool {
        if (width < 1 || height < 1 || width > 8192 || height > 8192 ||
            (jlong)width*height > 24000000 || vertices < 3 || vertices % 3 || vertices > 6000000 ||
            !parameters || !argb || !ids || (*env)->GetArrayLength(env,parameters) < 20 ||
            (*env)->GetArrayLength(env,argb) < width*height || (*env)->GetArrayLength(env,ids) < width*height)
            return JNI_FALSE;
        const void *data = NULL;
        if (packed) {
            if ((*env)->GetDirectBufferCapacity(env,packed) < (jlong)vertices*48) return JNI_FALSE;
            data = (*env)->GetDirectBufferAddress(env,packed);
            if (!data) return JNI_FALSE;
        }
        float q[20];
        (*env)->GetFloatArrayRegion(env,parameters,0,20,q);
        if ((*env)->ExceptionCheck(env)) return JNI_FALSE;
        for (int i=0; i<20; i++) if (!isfinite(q[i])) return JNI_FALSE;
        if (q[12] <= 0) return JNI_FALSE;
        @synchronized([GKBackend class]) {
            @try {
                if (![backend draw:data vertices:vertices params:q width:width height:height]) return JNI_FALSE;
                // Pin/copy Java buffers only after the GPU has completed the frame.
                jint *pixels = (*env)->GetIntArrayElements(env,argb,NULL);
                if (!pixels) return JNI_FALSE;
                jbyte *owners = (*env)->GetByteArrayElements(env,ids,NULL);
                if (!owners) {
                    (*env)->ReleaseIntArrayElements(env,argb,pixels,JNI_ABORT);
                    return JNI_FALSE;
                }
                @try {
                    [backend readColors:pixels ids:owners];
                } @finally {
                    (*env)->ReleaseByteArrayElements(env,ids,owners,0);
                    (*env)->ReleaseIntArrayElements(env,argb,pixels,0);
                }
                return JNI_TRUE;
            } @catch (NSException *error) {
                return JNI_FALSE;
            }
        }
    }
}
