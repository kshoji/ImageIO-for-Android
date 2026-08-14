/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
/**
 * @author Oleg V. Khaschansky
 * 
 */

#include "NativeImageFormat.h"
#include "exceptions.h"

#include <android/log.h>
#include <string.h>

#define LOG_TAG "ImageIO-lcmm"

jfieldID clr_NIF_cmmFormatID;
jfieldID clr_NIF_colsID;
jfieldID clr_NIF_rowsID;
jfieldID clr_NIF_scanlineStrideID;
jfieldID clr_NIF_imageDataID;
jfieldID clr_NIF_dataOffsetID;
jfieldID clr_NIF_alphaOffsetID;

static int nif_field_ids_ok = 0;

/*
 * Class:     org_apache_harmony_awt_gl_color_NativeImageFormat
 * Method:    initIDs
 * Signature: ()V
 */
JNIEXPORT void JNICALL Java_org_apache_harmony_awt_gl_color_NativeImageFormat_initIDs
(JNIEnv *env, jclass cls) {
    nif_field_ids_ok = 0;

    clr_NIF_cmmFormatID = (*env)->GetFieldID(env, cls, "cmmFormat", "I");
    if(clr_NIF_cmmFormatID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    clr_NIF_colsID = (*env)->GetFieldID(env, cls, "cols", "I");
    if(clr_NIF_colsID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    clr_NIF_rowsID = (*env)->GetFieldID(env, cls, "rows", "I");
    if(clr_NIF_rowsID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    clr_NIF_scanlineStrideID = (*env)->GetFieldID(env, cls, "scanlineStride", "I");
    if(clr_NIF_scanlineStrideID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    clr_NIF_imageDataID = (*env)->GetFieldID(env, cls, "imageData", "Ljava/lang/Object;");
    if(clr_NIF_imageDataID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    clr_NIF_dataOffsetID = (*env)->GetFieldID(env, cls, "dataOffset", "I");
    if(clr_NIF_dataOffsetID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    clr_NIF_alphaOffsetID = (*env)->GetFieldID(env, cls, "alphaOffset", "I");
    if(clr_NIF_alphaOffsetID == NULL) {
        throwNPException(env, "Unable to get field ID");
        return;
    }

    nif_field_ids_ok = 1;
}

/*
 * Reads Java NativeImageFormat fields only. Does NOT call GetPrimitiveArrayCritical:
 * JNI forbids other JNI calls while a critical array is pinned, so src+dst metadata
 * must be collected before either array is pinned (see pinImageFormat).
 */
ImageFormat* getImageFormat(JNIEnv* env, jobject jimft) {
    ImageFormat *imft;

    if (env == NULL) {
        return NULL;
    }
    if (jimft == NULL) {
        throwNPException(env, "NativeImageFormat object is null");
        return NULL;
    }
    if (!nif_field_ids_ok
            || clr_NIF_cmmFormatID == NULL
            || clr_NIF_colsID == NULL
            || clr_NIF_rowsID == NULL
            || clr_NIF_scanlineStrideID == NULL
            || clr_NIF_imageDataID == NULL
            || clr_NIF_dataOffsetID == NULL
            || clr_NIF_alphaOffsetID == NULL) {
        throwNPException(env, "NativeImageFormat field IDs not initialized");
        return NULL;
    }
    if ((*env)->ExceptionCheck(env)) {
        return NULL;
    }

    imft = malloc(sizeof(ImageFormat));
    if (imft == NULL) {
        throwNPException(env, "Out of memory creating ImageFormat");
        return NULL;
    }
    memset(imft, 0, sizeof(ImageFormat));

    imft->cmmFormat = (int) (*env)->GetIntField(env, jimft, clr_NIF_cmmFormatID);
    imft->cols = (int) (*env)->GetIntField(env, jimft, clr_NIF_colsID);
    imft->rows = (int) (*env)->GetIntField(env, jimft, clr_NIF_rowsID);
    imft->scanlineStride = (int) (*env)->GetIntField(env, jimft, clr_NIF_scanlineStrideID);
    imft->dataOffset = (int) (*env)->GetIntField(env, jimft, clr_NIF_dataOffsetID);
    imft->alphaOffset = (int) (*env)->GetIntField(env, jimft, clr_NIF_alphaOffsetID);
    if ((*env)->ExceptionCheck(env)) {
        free(imft);
        return NULL;
    }

    imft->jImageData = (jarray) (*env)->GetObjectField(env, jimft, clr_NIF_imageDataID);
    if (imft->jImageData == NULL) {
        throwNPException(env, "NativeImageFormat.imageData is null");
        free(imft);
        return NULL;
    }

    return imft;
}

int pinImageFormat(JNIEnv* env, ImageFormat* imft) {
    if (imft == NULL || imft->jImageData == NULL) {
        return 0;
    }
    if (imft->imageData != NULL) {
        return 1;
    }
    imft->imageData = (BYTE*) (*env)->GetPrimitiveArrayCritical(env, imft->jImageData, 0);
    if (imft->imageData == NULL) {
        throwNPException(env, "Error while accessing java image data");
        return 0;
    }
    return 1;
}

void releaseImageFormat(JNIEnv* env, ImageFormat* imft) {
    if(imft == NULL) return;

    if(imft->imageData != NULL && imft->jImageData != NULL) {
        (*env)->ReleasePrimitiveArrayCritical(env, imft->jImageData, imft->imageData, 0);
        imft->imageData = NULL;
    }

    free(imft);
}
