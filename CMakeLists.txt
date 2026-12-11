cmake_minimum_required(VERSION 3.16)

# ==========================================================================
# OpenBoard cmake build file
#
# Most important configuration variables:
#   CMAKE_INSTALL_PREFIX   
#       Path to install prefix, defaults to /usr/local (see cmake documentation)
#       Typically set to /usr or /opt
#   QT_VERSION
#       Qt Version to use
#       Set to empty, 5 or 6, defaults to auto-selection with preference to 5
#
# Typical invocation
#   cmake -S <srcdir> -B <builddir> -DCMAKE_INSTALL_PREFIX:PATH=/usr
#       or
#   cmake -S <srcdir> -B <builddir> -DCMAKE_INSTALL_PREFIX:PATH=/opt
#
# Build
#   cd <builddir>
#   cmake --build . [-j<n>]
#
# Package
#    cpack -G <DEB|RPM>
# ==========================================================================

# ==========================================================================
# Basic project information
# ==========================================================================

include(cmake/Version.cmake)

project(openboard
    VERSION ${VERSION_NUMBER}
    DESCRIPTION "Master Board is a whiteboard and PDF annotation app. It is a modified version of OpenBoard (GPLv3), which was forked from Open-Sankore and Uniboard."
    HOMEPAGE_URL "https://github.com/inversorchileno/MasterBoard"
    LANGUAGES CXX
)

add_compile_definitions(UBVERSION="${VERSION}")

# The number of the build, compared with the latest release by About > Update.
if(DEFINED ENV{LIBERTYBOARD_BUILD} AND NOT "$ENV{LIBERTYBOARD_BUILD}" STREQUAL "")
    add_compile_definitions(LIBERTYBOARD_BUILD=$ENV{LIBERTYBOARD_BUILD})
endif()


# ==========================================================================
# Configuration options
# ==========================================================================

set(QT_VERSION "" CACHE STRING "Qt major version number to use - empty, 5 or 6")

# Internal setting
set(QAPPLICATION_CLASS QApplication CACHE STRING "Inheritance class for SingleApplication - do not change")


# ==========================================================================
# Non-source file locations
# ==========================================================================

set(OPENBOARD_QRC_FILE      resources/OpenBoard.qrc)

set(OPENBOARD_FORMS_DIR     resources/forms src/web/simplebrowser)
set(OPENBOARD_TS_DIR        resources/i18n)
set(OPENBOARD_FONT_DIR      resources/customizations resources/fonts)
set(OPENBOARD_ETC_DIR       resources/etc)
set(OPENBOARD_LIBRARY_DIR   resources/library)
set(OPENBOARD_STARTUP_HINTS resources/startupHints)

set(OPENBOARD_ETC_FILE      ${OPENBOARD_ETC_DIR}/LibertyBoard.config
                            ${OPENBOARD_ETC_DIR}/LibertyBoard.css
                            ${OPENBOARD_ETC_DIR}/widgets.md5sum)
set(OPENBOARD_TEMPLATE_FILE ${OPENBOARD_ETC_DIR}/asyncAPI.js
                            ${OPENBOARD_ETC_DIR}/intranet-podcast-metadata.template
                            ${OPENBOARD_ETC_DIR}/npapi-wrapper.config.xml)

set(OPENBOARD_ICON_FILE     resources/images/ch.openboard.OpenBoard.svg)
set(OPENBOARD_DESKTOP_FILE  resources/linux/ch.openboard.OpenBoard.desktop)
set(OPENBOARD_MIMETYPE_FILE resources/linux/ch.openboard.openboard-ubz.xml)
set(OPENBOARD_MIMEICON_FILE resources/linux/ch.openboard.application-ubz.svg)


# ==========================================================================
# Basic compiler settings
# ==========================================================================

set(CMAKE_CXX_STANDARD 17 CACHE STRING "C++ standard to use - defaults to C++17")
set(CMAKE_INCLUDE_CURRENT_DIR ON)
set(CMAKE_AUTOMOC ON)
set(CMAKE_AUTOUIC ON)

list(APPEND CMAKE_AUTOUIC_SEARCH_PATHS 
    ${OPENBOARD_FORMS_DIR}
)

message(STATUS "Using C++" ${CMAKE_CXX_STANDARD})

# OpenMP support (skipped on Android to avoid an unbundled libomp.so dependency)
if(NOT ANDROID)
    include(FindOpenMP)

    if(OPENMP_FOUND)
        string(APPEND CMAKE_CXX_FLAGS " " ${OpenMP_CXX_FLAGS})
    endif()
endif()


# ==========================================================================
# Target and dependencies
#
# Note: the executable is using lowercase on all platforms
# ==========================================================================

if(ANDROID)
    find_package(Qt6 REQUIRED COMPONENTS Core)
    qt_add_executable(${PROJECT_NAME} MANUAL_FINALIZATION)
    target_compile_definitions(${PROJECT_NAME} PRIVATE
        UB_NO_WEBENGINE
        UB_NO_PODCAST
        UB_NO_DESKTOP_MODE
        UB_NO_PRINT_DIALOG
        UB_NO_SINGLEAPPLICATION
    )
    set_target_properties(${PROJECT_NAME} PROPERTIES
        QT_ANDROID_PACKAGE_SOURCE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/resources/android"
        QT_ANDROID_MIN_SDK_VERSION 28
        QT_ANDROID_TARGET_SDK_VERSION 34
        QT_ANDROID_VERSION_NAME "${VERSION}"
    )
    if(DEFINED ENV{LIBERTYBOARD_BUILD} AND NOT "$ENV{LIBERTYBOARD_BUILD}" STREQUAL "")
        set_target_properties(${PROJECT_NAME} PROPERTIES
            QT_ANDROID_VERSION_CODE "$ENV{LIBERTYBOARD_BUILD}"
        )
    else()
        set_target_properties(${PROJECT_NAME} PROPERTIES
            QT_ANDROID_VERSION_CODE 1
        )
    endif()
else()
    add_executable(${PROJECT_NAME})
endif()

# macOS: the Objective-C++ of the platform, and an application bundle.
if(APPLE)
    enable_language(OBJCXX)
    set(LIBERTYBOARD_BUNDLE_VERSION "${VERSION}")
    configure_file(resources/macx/MasterBoard.Info.plist.in ${PROJECT_BINARY_DIR}/Info.plist @ONLY)
    set_target_properties(${PROJECT_NAME} PROPERTIES
        MACOSX_BUNDLE TRUE
        OUTPUT_NAME MasterBoard
        MACOSX_BUNDLE_INFO_PLIST ${PROJECT_BINARY_DIR}/Info.plist
    )
    target_compile_definitions(${PROJECT_NAME} PRIVATE Q_WS_MACX)
    target_compile_options(${PROJECT_NAME} PRIVATE -Wno-overloaded-virtual)
    target_link_libraries(${PROJECT_NAME} PRIVATE
        "-framework Foundation" "-framework Cocoa" "-framework Carbon"
        "-framework AVFoundation" "-framework CoreMedia" "-framework ApplicationServices"
    )
endif()

# manage dependencies
include(cmake/DependencyQt.cmake)
include(cmake/DependencyOpenSSL.cmake)
include(cmake/DependencyPoppler.cmake)
include(cmake/DependencyZlib.cmake)
include(cmake/DependencyQuaZip.cmake)
if(NOT ANDROID)
    include(cmake/DependencyFFmpeg.cmake)
endif()
if(CMAKE_SYSTEM_NAME STREQUAL Linux AND NOT ANDROID)
    include(cmake/DependencyX11.cmake)
endif()

# add source path to include directories
target_include_directories(${PROJECT_NAME} PRIVATE
    src
)

# add sources from subdirectories
add_subdirectory(src/adaptors)
add_subdirectory(src/api)
add_subdirectory(src/board)
add_subdirectory(src/core)
if(NOT ANDROID)
    add_subdirectory(src/desktop)
endif()
add_subdirectory(src/document)
add_subdirectory(src/domain)
add_subdirectory(src/frameworks)
add_subdirectory(src/globals)
add_subdirectory(src/gui)
add_subdirectory(src/network)
add_subdirectory(src/pdf)
add_subdirectory(src/pdf-merger)
if(NOT ANDROID)
    add_subdirectory(src/podcast)
    add_subdirectory(src/singleapplication)
endif()
add_subdirectory(src/tools)
if(NOT ANDROID)
    add_subdirectory(src/web)
endif()
add_subdirectory(plugins/cffadaptor/src)
add_subdirectory(resources/forms)

# statically link singleapplication
if(NOT ANDROID)
    target_link_libraries(${PROJECT_NAME} PRIVATE
        SingleApplication::SingleApplication
    )
endif()


# ==========================================================================
# Resources
# ==========================================================================

if(Qt5_VERSION AND Qt5_VERSION VERSION_LESS "5.15")
    qt5_add_resources(OPENBOARD_RESOURCES ${OPENBOARD_QRC_FILE})
else()
    qt_add_resources(OPENBOARD_RESOURCES ${OPENBOARD_QRC_FILE})
endif()

target_sources(${PROJECT_NAME} PRIVATE ${OPENBOARD_RESOURCES})


# ==========================================================================
# Translations
# ==========================================================================

file(GLOB OPENBOARD_TS_FILES ${OPENBOARD_TS_DIR}/*.ts)
set_source_files_properties(${OPENBOARD_TS_FILES} PROPERTIES OUTPUT_LOCATION ${PROJECT_BINARY_DIR}/i18n)

if(Qt5_VERSION AND Qt5_VERSION VERSION_LESS "5.15")
    qt5_add_translation(QM_FILES ${OPENBOARD_TS_FILES})
else()
    qt_add_translation(QM_FILES ${OPENBOARD_TS_FILES})
endif()

target_sources(${PROJECT_NAME} PRIVATE ${QM_FILES} ${OPENBOARD_TS_FILES})


# ==========================================================================
# Installation
# ==========================================================================

include(GNUInstallDirs)

# An AppImage finds its data beside the executable: usr/bin and
# usr/share/openboard, the configuration in usr/share/openboard/etc.
option(LIBERTYBOARD_RELOCATABLE "Find the data relative to the executable, as in an AppImage" OFF)

# set relative install paths
if(LIBERTYBOARD_RELOCATABLE)
    set(OPENBOARD_INSTALL_DATADIR ${CMAKE_INSTALL_DATADIR}/${PROJECT_NAME})
    set(OPENBOARD_INSTALL_SYSCONFDIR ${OPENBOARD_INSTALL_DATADIR}/etc)
elseif(CMAKE_INSTALL_PREFIX STREQUAL "/opt")
    set(OPENBOARD_INSTALL_SYSCONFDIR ${CMAKE_INSTALL_PREFIX}/${PROJECT_NAME}/etc)
    set(OPENBOARD_INSTALL_DATADIR ${PROJECT_NAME})
    set(CMAKE_INSTALL_BINDIR "/usr/bin")
    set(CMAKE_INSTALL_DATAROOTDIR "/usr/share")
else()
    set(SYSCONF_INSTALL_DIR ${CMAKE_INSTALL_FULL_SYSCONFDIR} CACHE PATH
        "Install directory for system-wide configuration files")
    set(OPENBOARD_INSTALL_SYSCONFDIR ${SYSCONF_INSTALL_DIR}/${PROJECT_NAME})
    set(OPENBOARD_INSTALL_DATADIR ${CMAKE_INSTALL_DATADIR}/${PROJECT_NAME})
endif()

# set absolute install paths
set(OPENBOARD_ETC_PREFIX "${OPENBOARD_INSTALL_SYSCONFDIR}")
set(OPENBOARD_APP_PREFIX "${CMAKE_INSTALL_PREFIX}/${OPENBOARD_INSTALL_DATADIR}")
set(OPENBOARD_TPL_PREFIX "${OPENBOARD_APP_PREFIX}/template")

message(STATUS "OpenBoard ETC_PREFIX is " ${OPENBOARD_ETC_PREFIX})
message(STATUS "OpenBoard APP_PREFIX is " ${OPENBOARD_APP_PREFIX})
message(STATUS "OpenBoard TPL_PREFIX is " ${OPENBOARD_TPL_PREFIX})

if(LIBERTYBOARD_RELOCATABLE)
    target_compile_definitions(${PROJECT_NAME} PRIVATE OPENBOARD_RELOCATABLE)
endif()

target_compile_definitions(${PROJECT_NAME} PRIVATE
    OPENBOARD_FHS_LAYOUT
    OPENBOARD_ETC_PREFIX=${OPENBOARD_ETC_PREFIX}
    OPENBOARD_APP_PREFIX=${OPENBOARD_APP_PREFIX}
    OPENBOARD_TPL_PREFIX=${OPENBOARD_TPL_PREFIX}
)

if(ANDROID)
    # Copy runtime assets (etc, fonts, customizations, library, translations) into
    # Android APK assets so UBPlatformUtils can unpack or read them at startup.
    set(ANDROID_ASSETS_DIR "${CMAKE_CURRENT_BINARY_DIR}/android-build/assets")
    add_custom_command(TARGET ${PROJECT_NAME} POST_BUILD
        WORKING_DIRECTORY "${CMAKE_CURRENT_SOURCE_DIR}"
        COMMAND ${CMAKE_COMMAND} -E make_directory "${ANDROID_ASSETS_DIR}/etc"
        COMMAND ${CMAKE_COMMAND} -E make_directory "${ANDROID_ASSETS_DIR}/i18n"
        COMMAND ${CMAKE_COMMAND} -E copy_if_different ${OPENBOARD_ETC_FILE} "${ANDROID_ASSETS_DIR}/etc/"
        COMMAND ${CMAKE_COMMAND} -E copy_directory "${CMAKE_CURRENT_SOURCE_DIR}/resources/customizations" "${ANDROID_ASSETS_DIR}/customizations"
        COMMAND ${CMAKE_COMMAND} -E copy_directory "${CMAKE_CURRENT_SOURCE_DIR}/resources/fonts" "${ANDROID_ASSETS_DIR}/fonts"
        COMMAND ${CMAKE_COMMAND} -E copy_directory "${CMAKE_CURRENT_SOURCE_DIR}/resources/library" "${ANDROID_ASSETS_DIR}/library"
        COMMAND ${CMAKE_COMMAND} -E copy_directory "${PROJECT_BINARY_DIR}/i18n" "${ANDROID_ASSETS_DIR}/i18n"
        COMMENT "Copying Master Board assets into Android APK"
    )
    qt_finalize_executable(${PROJECT_NAME})
else()
    # install files
    install(TARGETS   ${PROJECT_NAME}               RUNTIME BUNDLE DESTINATION .)
    install(DIRECTORY ${OPENBOARD_FONT_DIR}         DESTINATION ${OPENBOARD_INSTALL_DATADIR})
    install(DIRECTORY ${OPENBOARD_LIBRARY_DIR}      DESTINATION ${OPENBOARD_INSTALL_DATADIR})
    install(DIRECTORY ${OPENBOARD_STARTUP_HINTS}    DESTINATION ${OPENBOARD_INSTALL_DATADIR})
    install(DIRECTORY ${PROJECT_BINARY_DIR}/i18n    DESTINATION ${OPENBOARD_INSTALL_DATADIR})
    install(FILES     ${OPENBOARD_ETC_FILE}         DESTINATION ${OPENBOARD_INSTALL_SYSCONFDIR})
    install(FILES     ${OPENBOARD_TEMPLATE_FILE}    DESTINATION ${OPENBOARD_INSTALL_DATADIR}/template)
    install(FILES     ${OPENBOARD_ICON_FILE}        DESTINATION ${CMAKE_INSTALL_DATAROOTDIR}/icons/hicolor/scalable/apps)
    install(FILES     ${OPENBOARD_DESKTOP_FILE}     DESTINATION ${CMAKE_INSTALL_DATAROOTDIR}/applications)
    install(FILES     ${OPENBOARD_MIMETYPE_FILE}    DESTINATION ${CMAKE_INSTALL_DATAROOTDIR}/mime/packages)
    install(FILES     ${OPENBOARD_MIMEICON_FILE}    DESTINATION ${CMAKE_INSTALL_DATAROOTDIR}/icons/hicolor/scalable/mimetypes)


    # ==========================================================================
    # Packaging
    # ==========================================================================

    include(InstallRequiredSystemLibraries)
    set(CPACK_RESOURCE_FILE_LICENSE "${CMAKE_CURRENT_SOURCE_DIR}/LICENSE")
    set(CPACK_PACKAGE_VERSION "${VERSION}")
    set(CPACK_PACKAGE_CONTACT "Master Board")
    set(CPACK_STRIP_FILES TRUE)

    # Debian specific settings
    set(CPACK_DEBIAN_FILE_NAME "DEB-DEFAULT")
    set(CPACK_DEBIAN_PACKAGE_SUGGESTS onboard)

    # RPM specific settings
    set(CPACK_RPM_FILE_NAME "RPM-DEFAULT")
    set(CPACK_RPM_PACKAGE_SUGGESTS onboard)

    # create packager
    include(CPack)
endif()
