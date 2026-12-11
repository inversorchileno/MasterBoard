# Find poppler

if(ANDROID)
    find_library(POPPLER_CORE_LIB NAMES poppler REQUIRED)
    find_library(POPPLER_CPP_LIB NAMES poppler-cpp REQUIRED)
    find_library(FREETYPE_LIB NAMES freetype REQUIRED)
    find_library(OPENJP2_LIB NAMES openjp2 REQUIRED)
    find_library(JPEG_LIB NAMES jpeg REQUIRED)
    find_library(PNG_LIB NAMES png16 png REQUIRED)
    find_path(POPPLER_INCLUDE_DIR NAMES poppler/PDFDoc.h REQUIRED)
    target_include_directories(${PROJECT_NAME} PRIVATE
        "${POPPLER_INCLUDE_DIR}"
        "${POPPLER_INCLUDE_DIR}/poppler"
    )
    target_link_libraries(${PROJECT_NAME} PRIVATE
        "${POPPLER_CPP_LIB}"
        "${POPPLER_CORE_LIB}"
        "${FREETYPE_LIB}"
        "${OPENJP2_LIB}"
        "${JPEG_LIB}"
        "${PNG_LIB}"
        z
    )
    return()
endif()

find_package(Poppler QUIET COMPONENTS Core Cpp)

if (Poppler_FOUND)
    target_link_libraries(${PROJECT_NAME} PRIVATE
        Poppler::Core
        Poppler::Cpp
    )
else()
    find_package(PkgConfig REQUIRED)
    pkg_check_modules(Poppler REQUIRED IMPORTED_TARGET poppler poppler-cpp)

    if (Poppler_FOUND)
        target_link_libraries(${PROJECT_NAME} PRIVATE
            PkgConfig::Poppler
        )
    endif()

endif()
