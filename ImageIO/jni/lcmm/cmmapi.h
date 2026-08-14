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
 * Little CMS 2 public-API wrappers used by Harmony NativeCMM.
 * Transforms are stored as CmmXform (profile list + cached cmsHTRANSFORM)
 * because lcms2 requires I/O pixel formats at cmsCreateMultiprofileTransform
 * time; cmsChangeBuffersFormat cannot change channel count (e.g. RGB→GRAY).
 */

#ifndef _Included_cmmapi
#define _Included_cmmapi

#include <lcms2.h>
#include <stddef.h>

typedef cmsUInt8Number BYTE;
typedef cmsUInt8Number *LPBYTE;
typedef cmsUInt16Number WORD;
typedef cmsUInt16Number *LPWORD;
typedef cmsUInt32Number DWORD;
typedef cmsBool LCMSBOOL;
typedef void *LPVOID;

#ifndef RGB_8_TO_16
#define RGB_8_TO_16(rgb) ((WORD) ((((WORD) (rgb)) << 8) | (rgb)))
#endif
#ifndef RGB_16_TO_8
#define RGB_16_TO_8(rgb) ((BYTE) ((((unsigned)(rgb) * 65281U + 8388608U) >> 24) & 0xFF))
#endif

typedef struct CmmXform CmmXform;

cmsHPROFILE cmmOpenProfile(LPBYTE dataPtr, DWORD dwSize);
cmsHPROFILE cmmCreateStandardProfile(int cspace);
LCMSBOOL cmmCloseProfile(cmsHPROFILE hProfile);

size_t cmmGetProfileSize(cmsHPROFILE hProfile);
void cmmGetProfile(cmsHPROFILE hProfile, LPBYTE data, size_t dataSize);

LCMSBOOL cmmGetProfileHeader(cmsHPROFILE hProfile, LPBYTE data, size_t dwLen);
LCMSBOOL cmmSetProfileHeader(cmsHPROFILE hProfile, LPBYTE data);

LCMSBOOL cmmGetProfileElement(cmsHPROFILE hProfile, cmsTagSignature sig, LPBYTE data, size_t *dataSize);
long cmmGetProfileElementSize(cmsHPROFILE hProfile, cmsTagSignature sig);
LCMSBOOL cmmSetProfileElement(cmsHPROFILE hProfile, cmsTagSignature sig, LPVOID data, size_t size);

CmmXform *cmmCreateMultiprofileTransform(cmsHPROFILE hProfiles[], int nProfiles, int Intent);
void cmmDeleteTransform(CmmXform *xform);
cmsHTRANSFORM cmmPrepareTransform(CmmXform *xform, cmsUInt32Number inFmt, cmsUInt32Number outFmt);

#endif
