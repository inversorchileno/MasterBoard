/*
 * Copyright (C) 2015-2026 Département de l'Instruction Publique (DIP-SEM)
 *
 * This file is part of OpenBoard.
 *
 * OpenBoard is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3 of the License,
 * with a specific linking exception for the OpenSSL project's
 * "OpenSSL" library (or with modified versions of it that use the
 * same license as the "OpenSSL" library).
 *
 * OpenBoard is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with OpenBoard. If not, see <http://www.gnu.org/licenses/>.
 */

#include "UBReadingMode.h"

#include <functional>

#include <QApplication>
#include <QCheckBox>
#include <QColor>
#include <QEvent>
#include <QFrame>
#include <QHBoxLayout>
#include <QIntValidator>
#include <QKeyEvent>
#include <QLabel>
#include <QLayout>
#include <QLineEdit>
#include <QMenuBar>
#include <QMouseEvent>
#include <QPainter>
#include <QPainterPath>
#include <QScreen>
#include <QTimer>
#include <QToolBar>
#include <QToolButton>
#include <QVBoxLayout>
#include <QWidget>

#include "board/UBBoardController.h"
#include "board/UBBoardPaletteManager.h"
#include "board/UBBoardView.h"
#include "board/UBDrawingController.h"
#include "core/UBApplication.h"
#include "core/UBApplicationController.h"
#include "core/UBSetting.h"
#include "core/UBSettings.h"
#include "document/UBDocumentContainer.h"
#include "document/UBDocumentProxy.h"
#include "gui/UBCanvasRulers.h"
#include "gui/UBMainWindow.h"
#include "gui/UBPagesSidebar.h"
#include "gui/UBReadAloud.h"
#include "gui/UBStylusPalette.h"
#include "gui/UBToolColorIcon.h"
#include "gui/UBToolOptionsWidgets.h"
#include "gui/UBZoomPalette.h"

namespace
{
    bool sReadingModeActive = false;

    QIcon toneSwatchIcon(UBReadingMode::Tone tone)
    {
        QPixmap pixmap(20, 20);
        pixmap.fill(Qt::transparent);
        QPainter painter(&pixmap);
        painter.setRenderHint(QPainter::Antialiasing);

        QColor fill;
        QColor ring;

        switch (tone)
        {
            case UBReadingMode::Tone::Sepia:
                fill = QColor("#f6e8c2");
                ring = QColor("#c9a96a");
                break;
            case UBReadingMode::Tone::Dark:
                fill = QColor("#1f232b");
                ring = QColor("#8ea2c8");
                break;
            case UBReadingMode::Tone::Normal:
                fill = QColor("#ffffff");
                ring = QColor("#9aa3b2");
                break;
        }

        painter.setPen(QPen(ring, 1.8));
        painter.setBrush(fill);
        painter.drawEllipse(QRectF(2.5, 2.5, 15, 15));

        if (tone == UBReadingMode::Tone::Dark)
        {
            // Small crescent inside the dark disc so night mode is obvious at a glance.
            QPainterPath moon;
            moon.addEllipse(QRectF(5.5, 5.5, 9, 9));
            QPainterPath bite;
            bite.addEllipse(QRectF(8.5, 4.0, 8, 8));
            painter.setPen(Qt::NoPen);
            painter.fillPath(moon.subtracted(bite), QColor("#f6d77a"));
        }

        return QIcon(pixmap);
    }

    QIcon colorDotIcon(const QColor& color)
    {
        QPixmap pixmap(16, 16);
        pixmap.fill(Qt::transparent);
        QPainter painter(&pixmap);
        painter.setRenderHint(QPainter::Antialiasing);
        QColor solid = color.isValid() ? color : QColor("#ffff00");
        solid.setAlpha(255);
        painter.setPen(QPen(QColor(255, 255, 255, 200), 1.4));
        painter.setBrush(solid);
        painter.drawEllipse(QRectF(2.5, 2.5, 11, 11));
        return QIcon(pixmap);
    }

    QIcon readAloudBarIcon()
    {
        QPixmap pixmap(20, 20);
        pixmap.fill(Qt::transparent);
        QPainter painter(&pixmap);
        painter.setRenderHint(QPainter::Antialiasing);

        QPainterPath speaker;
        speaker.moveTo(2.5, 7.5);
        speaker.lineTo(6.0, 7.5);
        speaker.lineTo(10.5, 3.8);
        speaker.lineTo(10.5, 16.2);
        speaker.lineTo(6.0, 12.5);
        speaker.lineTo(2.5, 12.5);
        speaker.closeSubpath();

        painter.setPen(Qt::NoPen);
        painter.setBrush(QColor("#6ea8fe"));
        painter.drawPath(speaker);

        QPen wavePen(QColor("#f0ebe0"), 1.6, Qt::SolidLine, Qt::RoundCap);
        painter.setPen(wavePen);
        painter.setBrush(Qt::NoBrush);
        painter.drawArc(QRectF(10.0, 6.2, 5.2, 7.6), -50 * 16, 100 * 16);
        painter.drawArc(QRectF(11.6, 3.8, 7.0, 12.4), -50 * 16, 100 * 16);
        return QIcon(pixmap);
    }

    QFrame* makeDivider(QWidget* parent)
    {
        auto line = new QFrame(parent);
        line->setObjectName("readingBarDivider");
        line->setFixedSize(1, 20);
        return line;
    }

    QString colorSettingName(const QColor& color)
    {
        return color.isValid() ? color.name(QColor::HexRgb) : QString();
    }
}

/**
 * @brief Compact popup above the reading bar for choosing the highlight color,
 * height, opacity and the PDF fit-to-text option.
 */
class UBReadingHighlightPopup : public QFrame
{
public:
    explicit UBReadingHighlightPopup(UBReadingMode* mode, QWidget* parent = nullptr)
        : QFrame(parent, Qt::Popup | Qt::FramelessWindowHint)
    {
        setObjectName("readingHighlightPopup");
        setAttribute(Qt::WA_StyledBackground, true);
        setStyleSheet(
            "#readingHighlightPopup { background: #262930; border: 1px solid #4a505d; border-radius: 10px; }"
            + toolOptionsStyleSheet());

        auto layout = new QVBoxLayout(this);
        layout->setContentsMargins(12, 10, 12, 10);
        layout->setSpacing(8);

        auto title = new QLabel(UBReadingMode::tr("Text highlight"), this);
        title->setStyleSheet("QLabel { color: #f4f4f4; font-weight: bold; font-size: 12px; }");
        layout->addWidget(title);

        mColors = new UBColorSwatches(UBColorSwatches::standardColors(), false, this);
        mColors->setThreeRows();
        layout->addWidget(mColors);

        mFitText = new QCheckBox(UBReadingMode::tr("Fit to the text size"), this);
        mFitText->setToolTip(UBReadingMode::tr("On a PDF, the band takes the height of the line of text, with a little margin."));
        layout->addWidget(mFitText);

        auto heightLabel = new QLabel(UBReadingMode::tr("Height"), this);
        heightLabel->setStyleSheet("QLabel { color: #c8ccd4; font-size: 11px; }");
        layout->addWidget(heightLabel);
        mHeight = new UBValueSlider({ 8, 12, 16, 20, 30, 40, 60 }, UBReadingMode::tr(" pt"), 0, this);
        mHeight->setCompact();
        layout->addWidget(mHeight);

        auto opacityLabel = new QLabel(UBReadingMode::tr("Opacity"), this);
        opacityLabel->setStyleSheet("QLabel { color: #c8ccd4; font-size: 11px; }");
        layout->addWidget(opacityLabel);
        mOpacity = new UBValueSlider({ 10, 25, 50, 75, 100 }, UBReadingMode::tr(" %"), 0, this);
        mOpacity->setCompact();
        layout->addWidget(mOpacity);

        UBSettings* settings = UBSettings::settings();

        QObject::connect(mColors, &UBColorSwatches::colorChosen, this, [settings, mode](const QColor& color) {
            settings->highlightSettings.strokeColor->set(colorSettingName(color));

            if (mode && mode->isEnabled())
            {
                UBDrawingController::drawingController()->setStylusTool(UBStylusTool::Highlight);
            }
        });

        QObject::connect(mFitText, &QCheckBox::toggled, this, [settings](bool on) {
            settings->highlightFitText->set(on);
        });

        QObject::connect(mHeight, &UBValueSlider::valueChanged, this, [settings](qreal width) {
            settings->highlightSettings.width->set(width);
        });

        QObject::connect(mOpacity, &UBValueSlider::valueChanged, this, [settings](qreal opacity) {
            settings->highlightSettings.opacity->set(opacity / 100.0);
        });

        refresh();
    }

    void refresh()
    {
        UBSettings* settings = UBSettings::settings();
        const QColor color(settings->highlightSettings.strokeColor->get().toString());
        mColors->setCurrentColor(color.isValid() ? color : QColor("#ffff00"));

        const QSignalBlocker blockFit(mFitText);
        mFitText->setChecked(settings->highlightFitText->get().toBool());

        const QSignalBlocker blockHeight(mHeight);
        mHeight->setValue(settings->highlightSettings.width->get().toReal());

        const QSignalBlocker blockOpacity(mOpacity);
        mOpacity->setValue(settings->highlightSettings.opacity->get().toReal() * 100.0);
    }

private:
    UBColorSwatches* mColors{nullptr};
    QCheckBox* mFitText{nullptr};
    UBValueSlider* mHeight{nullptr};
    UBValueSlider* mOpacity{nullptr};
};

/**
 * @brief Discreet floating pill bar at the bottom of the board in Reading mode:
 * page indicator, read aloud controls, text highlight toggle + options, tone
 * switcher (Sepia / Dark / Normal) and exit button.
 */
class UBReadingBar : public QFrame
{
public:
    explicit UBReadingBar(UBReadingMode* mode, QWidget* parent = nullptr)
        : QFrame(parent)
        , mMode(mode)
    {
        setObjectName("readingBar");
        setAttribute(Qt::WA_StyledBackground, true);

        auto layout = new QHBoxLayout(this);
        layout->setContentsMargins(12, 6, 12, 6);
        layout->setSpacing(6);

        // Page navigation and editable "current / total" indicator.
        mPrevPage = new QToolButton(this);
        mPrevPage->setText(QStringLiteral("\u25C0"));
        mPrevPage->setToolTip(UBReadingMode::tr("Previous page"));
        mPrevPage->setFixedSize(26, 26);

        mPageInput = new QLineEdit(this);
        mPageInput->setAlignment(Qt::AlignRight);
        mPageInput->setFixedSize(46, 24);
        mPageInput->setValidator(new QIntValidator(1, 99999, mPageInput));
        mPageInput->setToolTip(UBReadingMode::tr("Type a page number and press Enter"));

        mPageTotal = new QLabel(this);
        mPageTotal->setAlignment(Qt::AlignVCenter | Qt::AlignLeft);

        mNextPage = new QToolButton(this);
        mNextPage->setText(QStringLiteral("\u25B6"));
        mNextPage->setToolTip(UBReadingMode::tr("Next page"));
        mNextPage->setFixedSize(26, 26);

        layout->addWidget(mPrevPage);
        layout->addWidget(mPageInput);
        layout->addWidget(mPageTotal);
        layout->addWidget(mNextPage);
        layout->addWidget(makeDivider(this));

        // Read aloud controls: compact Play/Pause, plus Stop and Next page while active.
        mReadPlayPause = new QToolButton(this);
        mReadPlayPause->setToolButtonStyle(Qt::ToolButtonTextBesideIcon);
        mReadPlayPause->setIconSize(QSize(18, 18));
        mReadPlayPause->setFixedHeight(28);

        mReadStop = new QToolButton(this);
        mReadStop->setIcon(optionIcon(UBOptionIcon::Stop));
        mReadStop->setIconSize(QSize(16, 16));
        mReadStop->setFixedSize(28, 28);
        mReadStop->setToolTip(UBReadingMode::tr("Stop reading aloud"));
        mReadStop->hide();

        mReadNext = new QToolButton(this);
        mReadNext->setIcon(optionIcon(UBOptionIcon::NextPage));
        mReadNext->setIconSize(QSize(16, 16));
        mReadNext->setFixedSize(28, 28);
        mReadNext->setToolTip(UBReadingMode::tr("Read the next page"));
        mReadNext->hide();

        layout->addWidget(mReadPlayPause);
        layout->addWidget(mReadStop);
        layout->addWidget(mReadNext);
        layout->addWidget(makeDivider(this));

        // Text highlight toggle + compact options popup.
        mHighlightButton = new QToolButton(this);
        mHighlightButton->setCheckable(true);
        mHighlightButton->setToolButtonStyle(Qt::ToolButtonTextBesideIcon);
        mHighlightButton->setIconSize(QSize(20, 20));
        mHighlightButton->setFixedHeight(28);
        mHighlightButton->setText(UBReadingMode::tr("Highlight"));
        mHighlightButton->setToolTip(UBReadingMode::tr("Highlight text (off: drag to pan the page)"));

        mHighlightOptionsButton = new QToolButton(this);
        mHighlightOptionsButton->setToolButtonStyle(Qt::ToolButtonTextBesideIcon);
        mHighlightOptionsButton->setIconSize(QSize(14, 14));
        mHighlightOptionsButton->setText(QStringLiteral("\u25BE"));
        mHighlightOptionsButton->setFixedHeight(28);
        mHighlightOptionsButton->setToolTip(UBReadingMode::tr("Highlight color and options"));

        layout->addWidget(mHighlightButton);
        layout->addWidget(mHighlightOptionsButton);
        layout->addWidget(makeDivider(this));

        // Reading tone cycle: Sepia -> Dark -> Normal.
        mToneButton = new QToolButton(this);
        mToneButton->setToolButtonStyle(Qt::ToolButtonTextBesideIcon);
        mToneButton->setIconSize(QSize(18, 18));
        mToneButton->setFixedHeight(28);
        mToneButton->setToolTip(UBReadingMode::tr("Switch reading tone: Sepia, Dark or Normal"));

        layout->addWidget(mToneButton);
        layout->addWidget(makeDivider(this));

        // Exit Reading mode.
        mExitButton = new QToolButton(this);
        mExitButton->setText(UBReadingMode::tr("Exit"));
        mExitButton->setToolTip(UBReadingMode::tr("Exit reading mode (Esc)"));
        mExitButton->setFixedHeight(28);
        layout->addWidget(mExitButton);

        mHighlightPopup = new UBReadingHighlightPopup(mode, this);

        // Wire controls.
        QObject::connect(mPrevPage, &QToolButton::clicked, this, []() {
            UBApplication::boardController->previousScene();
        });
        QObject::connect(mNextPage, &QToolButton::clicked, this, []() {
            UBApplication::boardController->nextScene();
        });
        QObject::connect(mPageInput, &QLineEdit::returnPressed, this, [this]() {
            goToTypedPage();
        });

        UBReadAloud* voice = UBReadAloud::instance();
        QObject::connect(mReadPlayPause, &QToolButton::clicked, this, [voice]() {
            if (voice->isReading())
            {
                voice->pause();
            }
            else
            {
                voice->play();
            }
        });
        QObject::connect(mReadStop, &QToolButton::clicked, voice, &UBReadAloud::stop);
        QObject::connect(mReadNext, &QToolButton::clicked, voice, &UBReadAloud::nextPage);
        QObject::connect(voice, &UBReadAloud::readingChanged, this, [this]() {
            updateReadAloud();
        });

        QObject::connect(mHighlightButton, &QToolButton::toggled, this, [this](bool on) {
            if (mOnHighlightToggled)
            {
                mOnHighlightToggled(on);
            }
        });

        QObject::connect(mHighlightOptionsButton, &QToolButton::clicked, this, [this]() {
            toggleHighlightPopup();
        });

        QObject::connect(mToneButton, &QToolButton::clicked, mode, &UBReadingMode::cycleTone);
        QObject::connect(mExitButton, &QToolButton::clicked, mode, [mode]() {
            mode->setEnabled(false);
        });

        QObject::connect(UBApplication::boardController, &UBBoardController::activeSceneChanged, this, [this]() {
            updatePage();
        });
        QObject::connect(UBApplication::boardController, &UBBoardController::pageSelectionChanged, this, [this]() {
            updatePage();
        });
        QObject::connect(UBSettings::settings()->highlightSettings.strokeColor, &UBSetting::changed, this, [this]() {
            updateHighlightIcon();
        });

        updateHighlightIcon();
        updateReadAloud();
        updatePage();
        applyTone(UBReadingMode::Tone::Sepia);
    }

    void setOnHighlightToggled(std::function<void(bool)> callback)
    {
        mOnHighlightToggled = std::move(callback);
    }

    void setOnSizeChanged(std::function<void()> callback)
    {
        mOnSizeChanged = std::move(callback);
    }

    void setHighlightChecked(bool checked)
    {
        const QSignalBlocker blocker(mHighlightButton);
        mHighlightButton->setChecked(checked);
    }

    void setHighlightEnabled(bool enabled)
    {
        mHighlightButton->setEnabled(enabled);
        mHighlightOptionsButton->setEnabled(enabled);

        if (!enabled)
        {
            hideHighlightPopup();
        }
    }

    void hideHighlightPopup()
    {
        if (mHighlightPopup && mHighlightPopup->isVisible())
        {
            mHighlightPopup->hide();
        }
    }

    bool isHighlightPopupVisible() const
    {
        return mHighlightPopup && mHighlightPopup->isVisible();
    }

    bool isPageInputFocused() const
    {
        return mPageInput && mPageInput->hasFocus();
    }

    void cancelPageInput()
    {
        if (mPageInput)
        {
            mPageInput->clearFocus();
            updatePage();
        }
    }

    void updatePage()
    {
        const auto document = UBApplication::boardController->selectedDocument();
        const int pageCount = document ? document->pageCount() : 0;
        const int page = UBDocumentContainer::pageFromSceneIndex(UBApplication::boardController->activeSceneIndex());

        if (!mPageInput->hasFocus())
        {
            mPageInput->setText(QString::number(pageCount > 0 ? page : 0));
        }

        mPageTotal->setText(QStringLiteral("/ %1").arg(pageCount));
        mPrevPage->setEnabled(page > 1);
        mNextPage->setEnabled(page < pageCount);
        adjustSize();

        if (mOnSizeChanged)
        {
            mOnSizeChanged();
        }
    }

    void updateReadAloud()
    {
        UBReadAloud* voice = UBReadAloud::instance();
        const bool reading = voice->isReading();
        const bool paused = voice->isPaused();
        const bool active = reading || paused;

        if (reading)
        {
            mReadPlayPause->setIcon(optionIcon(UBOptionIcon::Pause));
            mReadPlayPause->setText(UBReadingMode::tr("Pause"));
            mReadPlayPause->setToolTip(UBReadingMode::tr("Pause reading aloud"));
        }
        else if (paused)
        {
            mReadPlayPause->setIcon(optionIcon(UBOptionIcon::Play));
            mReadPlayPause->setText(UBReadingMode::tr("Resume"));
            mReadPlayPause->setToolTip(UBReadingMode::tr("Resume reading aloud"));
        }
        else
        {
            mReadPlayPause->setIcon(readAloudBarIcon());
            mReadPlayPause->setText(UBReadingMode::tr("Read aloud"));
            mReadPlayPause->setToolTip(UBReadingMode::tr("Read the document aloud from this page"));
        }

        mReadStop->setVisible(active);
        mReadNext->setVisible(active);
        adjustSize();

        if (mOnSizeChanged)
        {
            mOnSizeChanged();
        }
    }

    void applyTone(UBReadingMode::Tone tone)
    {
        QString background;
        QString border;
        QString text;
        QString hover;
        QString checked;
        QString inputBg;
        QString divider;
        QString toneLabel;

        switch (tone)
        {
            case UBReadingMode::Tone::Sepia:
                background = QStringLiteral("rgba(48, 39, 28, 236)");
                border = QStringLiteral("rgba(218, 196, 152, 110)");
                text = QStringLiteral("#f7eedb");
                hover = QStringLiteral("rgba(246, 232, 194, 42)");
                checked = QStringLiteral("rgba(232, 188, 72, 95)");
                inputBg = QStringLiteral("rgba(28, 22, 16, 210)");
                divider = QStringLiteral("rgba(218, 196, 152, 75)");
                toneLabel = UBReadingMode::tr("Sepia");
                break;
            case UBReadingMode::Tone::Dark:
                background = QStringLiteral("rgba(40, 44, 52, 240)");
                border = QStringLiteral("rgba(255, 255, 255, 65)");
                text = QStringLiteral("#f0f2f5");
                hover = QStringLiteral("rgba(255, 255, 255, 36)");
                checked = QStringLiteral("rgba(95, 148, 232, 105)");
                inputBg = QStringLiteral("rgba(22, 24, 30, 220)");
                divider = QStringLiteral("rgba(255, 255, 255, 55)");
                toneLabel = UBReadingMode::tr("Dark");
                break;
            case UBReadingMode::Tone::Normal:
                background = QStringLiteral("rgba(34, 38, 46, 232)");
                border = QStringLiteral("rgba(255, 255, 255, 50)");
                text = QStringLiteral("#f0f2f5");
                hover = QStringLiteral("rgba(255, 255, 255, 34)");
                checked = QStringLiteral("rgba(95, 148, 232, 105)");
                inputBg = QStringLiteral("rgba(18, 20, 26, 210)");
                divider = QStringLiteral("rgba(255, 255, 255, 50)");
                toneLabel = UBReadingMode::tr("Normal");
                break;
        }

        setStyleSheet(QStringLiteral(
            "#readingBar { background: %1; border: 1px solid %2; border-radius: 20px; }"
            "#readingBar QLabel { color: %3; background: transparent; font-size: 12px; }"
            "#readingBar QLineEdit { background: %6; color: %3; border: 1px solid %2; border-radius: 5px; padding: 0px 4px; font-size: 12px; }"
            "#readingBar QToolButton { color: %3; background: transparent; border: none; border-radius: 10px; padding: 2px 7px; font-size: 12px; }"
            "#readingBar QToolButton:hover { background: %4; }"
            "#readingBar QToolButton:checked { background: %5; border: 1px solid %2; }"
            "#readingBar QToolButton:disabled { color: rgba(180, 180, 180, 110); }"
            "#readingBarDivider { background: %7; border: none; }")
            .arg(background, border, text, hover, checked, inputBg, divider));

        mToneButton->setIcon(toneSwatchIcon(tone));
        mToneButton->setText(toneLabel);
        adjustSize();

        if (mOnSizeChanged)
        {
            mOnSizeChanged();
        }
    }

    void updateHighlightIcon()
    {
        QIcon base;
        base.addFile(":/images/stylusPalette/highlight.svg", QSize(), QIcon::Normal, QIcon::Off);
        base.addFile(":/images/stylusPalette/highlightOn.svg", QSize(), QIcon::Normal, QIcon::On);
        const QColor color(UBSettings::settings()->highlightSettings.strokeColor->get().toString());
        const QColor resolved = color.isValid() ? color : QColor("#ffff00");
        mHighlightButton->setIcon(UBToolColorIcon::create(base, resolved));
        mHighlightOptionsButton->setIcon(colorDotIcon(resolved));
    }

protected:
    // Keep clicks on the reading bar from passing through to the page underneath.
    void mousePressEvent(QMouseEvent* event) override
    {
        event->accept();
    }

    void mouseReleaseEvent(QMouseEvent* event) override
    {
        event->accept();
    }

private:
    void goToTypedPage()
    {
        const auto document = UBApplication::boardController->selectedDocument();

        if (!document || document->pageCount() <= 0)
        {
            return;
        }

        const int page = qBound(1, mPageInput->text().toInt(), document->pageCount());
        UBApplication::boardController->setActiveDocumentScene(UBDocumentContainer::sceneIndexFromPage(page));
        mPageInput->clearFocus();
        updatePage();
    }

    void toggleHighlightPopup()
    {
        if (mHighlightPopup->isVisible())
        {
            mHighlightPopup->hide();
            return;
        }

        mHighlightPopup->refresh();
        mHighlightPopup->adjustSize();

        const QPoint buttonTop = mHighlightOptionsButton->mapToGlobal(QPoint(mHighlightOptionsButton->width() / 2, 0));
        QPoint pos(buttonTop.x() - mHighlightPopup->width() / 2, buttonTop.y() - mHighlightPopup->height() - 10);

        if (QScreen* screen = QApplication::screenAt(buttonTop))
        {
            const QRect bounds = screen->availableGeometry();
            pos.setX(qBound(bounds.left() + 8, pos.x(), bounds.right() - mHighlightPopup->width() - 8));
            pos.setY(qMax(bounds.top() + 8, pos.y()));
        }

        mHighlightPopup->move(pos);
        mHighlightPopup->show();
    }

    UBReadingMode* mMode{nullptr};
    QToolButton* mPrevPage{nullptr};
    QLineEdit* mPageInput{nullptr};
    QLabel* mPageTotal{nullptr};
    QToolButton* mNextPage{nullptr};
    QToolButton* mReadPlayPause{nullptr};
    QToolButton* mReadStop{nullptr};
    QToolButton* mReadNext{nullptr};
    QToolButton* mHighlightButton{nullptr};
    QToolButton* mHighlightOptionsButton{nullptr};
    QToolButton* mToneButton{nullptr};
    QToolButton* mExitButton{nullptr};
    UBReadingHighlightPopup* mHighlightPopup{nullptr};
    std::function<void(bool)> mOnHighlightToggled;
    std::function<void()> mOnSizeChanged;
};

UBReadingMode::UBReadingMode(UBMainWindow* mainWindow, QObject* parent)
    : QObject(parent)
    , mMainWindow(mainWindow)
{
    connect(UBDrawingController::drawingController(), &UBDrawingController::stylusToolChanged, this, [this]() {
        updateToolState();
    });
    connect(UBDrawingController::drawingController(), &UBDrawingController::canvasLockedChanged, this, [this]() {
        updateToolState();
    });
}

UBReadingMode::~UBReadingMode()
{
    if (mEnabled)
    {
        sReadingModeActive = false;
        UBBoardView::setReadingTone(UBBoardView::ReadingTone::None);
        UBCanvasRulers::setSuppressed(false);
    }
}

bool UBReadingMode::isEnabled() const
{
    return mEnabled;
}

UBReadingMode::Tone UBReadingMode::tone() const
{
    return mTone;
}

bool UBReadingMode::isActive()
{
    return sReadingModeActive;
}

void UBReadingMode::setEnabled(bool enabled)
{
    UBBoardController* board = UBApplication::boardController;

    if (enabled == mEnabled || !board || !mMainWindow)
    {
        emit enabledChanged(mEnabled);
        return;
    }

    UBBoardPaletteManager* palettes = board->paletteManager();
    UBDrawingController* drawing = UBDrawingController::drawingController();
    QWidget* sidebar = pagesSidebar();

    if (enabled)
    {
        mEnabled = true;
        sReadingModeActive = true;

        // Remember what was shown so leaving Reading mode restores the exact layout.
        mPreviousTool = drawing->stylusTool();
        mWasMenuBarVisible = mMainWindow->menuBar()->isVisible();
        mWasToolBarVisible = mMainWindow->boardToolBar->isVisible();
        mWasStylusVisible = palettes && palettes->stylusPalette() && palettes->stylusPalette()->isVisible();
        mWasZoomVisible = palettes && palettes->zoomPalette() && palettes->zoomPalette()->isVisible();
        mWasSidebarVisible = sidebar && sidebar->isVisible();

        mMainWindow->menuBar()->hide();
        mMainWindow->boardToolBar->hide();

        if (sidebar)
        {
            sidebar->hide();
        }

        if (palettes)
        {
            if (palettes->stylusPalette())
            {
                palettes->stylusPalette()->hide();
            }

            if (palettes->zoomPalette())
            {
                palettes->zoomPalette()->hide();
            }
        }

        UBCanvasRulers::setSuppressed(true);

        // Start in warm eye-protection Sepia and with Hand so dragging scrolls comfortably.
        ensureBar();
        setTone(Tone::Sepia);
        drawing->setStylusTool(UBStylusTool::Hand);
        updateToolState();

        mBar->updatePage();
        mBar->updateReadAloud();
        mBar->show();
        mBar->raise();
        placeBar();

        qApp->installEventFilter(this);
        emit enabledChanged(true);

        // Place the bar again once the hidden chrome finishes its layout pass.
        QTimer::singleShot(0, this, &UBReadingMode::placeBar);
        return;
    }

    // Leaving Reading mode.
    qApp->removeEventFilter(this);

    if (mBar)
    {
        mBar->hideHighlightPopup();
        mBar->hide();
    }

    mEnabled = false;
    sReadingModeActive = false;

    UBBoardView::setReadingTone(UBBoardView::ReadingTone::None);
    UBCanvasRulers::setSuppressed(false);
    drawing->setStylusTool(mPreviousTool);

    if (sidebar)
    {
        sidebar->setVisible(mWasSidebarVisible);
    }

    if (palettes)
    {
        if (palettes->stylusPalette())
        {
            palettes->stylusPalette()->setVisible(mWasStylusVisible);
        }

        if (palettes->zoomPalette())
        {
            palettes->zoomPalette()->setVisible(mWasZoomVisible);
        }
    }

    if (mWasMenuBarVisible && !mMainWindow->isFullScreen())
    {
        mMainWindow->menuBar()->show();
    }

    if (UBApplication::applicationController->displayMode() == UBApplicationController::Board)
    {
        mMainWindow->boardToolBar->setVisible(mWasToolBarVisible);
    }

    emit enabledChanged(false);

    QTimer::singleShot(0, this, []() {
        if (UBApplication::boardController && UBApplication::boardController->paletteManager())
        {
            UBApplication::boardController->paletteManager()->containerResized();
        }
    });
}

void UBReadingMode::setTone(Tone tone)
{
    mTone = tone;

    if (!mEnabled)
    {
        return;
    }

    UBBoardView::ReadingTone viewTone = UBBoardView::ReadingTone::Sepia;

    switch (tone)
    {
        case Tone::Sepia:
            viewTone = UBBoardView::ReadingTone::Sepia;
            break;
        case Tone::Dark:
            viewTone = UBBoardView::ReadingTone::Dark;
            break;
        case Tone::Normal:
            viewTone = UBBoardView::ReadingTone::Normal;
            break;
    }

    UBBoardView::setReadingTone(viewTone);

    if (mBar)
    {
        mBar->applyTone(tone);
    }
}

void UBReadingMode::cycleTone()
{
    switch (mTone)
    {
        case Tone::Sepia:
            setTone(Tone::Dark);
            break;
        case Tone::Dark:
            setTone(Tone::Normal);
            break;
        case Tone::Normal:
            setTone(Tone::Sepia);
            break;
    }
}

bool UBReadingMode::eventFilter(QObject* watched, QEvent* event)
{
    if (!mEnabled || event->type() != QEvent::KeyPress)
    {
        return QObject::eventFilter(watched, event);
    }

    auto keyEvent = static_cast<QKeyEvent*>(event);

    if (keyEvent->key() == Qt::Key_Escape)
    {
        if (mBar && mBar->isHighlightPopupVisible())
        {
            mBar->hideHighlightPopup();
            return true;
        }

        if (mBar && mBar->isPageInputFocused())
        {
            mBar->cancelPageInput();
            return true;
        }

        if (QApplication::activePopupWidget() || QApplication::activeModalWidget())
        {
            return QObject::eventFilter(watched, event);
        }

        setEnabled(false);
        return true;
    }

    return QObject::eventFilter(watched, event);
}

void UBReadingMode::ensureBar()
{
    if (mBar)
    {
        return;
    }

    UBBoardView* view = UBApplication::boardController->controlView();
    mBar = new UBReadingBar(this, view);
    mBar->setOnHighlightToggled([this](bool active) { setHighlightActive(active); });
    mBar->setOnSizeChanged([this]() { placeBar(); });
    mBar->hide();

    connect(view, &UBBoardView::resized, this, &UBReadingMode::placeBar);
}

void UBReadingMode::placeBar()
{
    if (!mBar || !mEnabled)
    {
        return;
    }

    UBBoardView* view = UBApplication::boardController->controlView();

    if (!view)
    {
        return;
    }

    mBar->adjustSize();
    const int margin = 16;
    const int x = qMax(margin, (view->width() - mBar->width()) / 2);
    const int y = qMax(margin, view->height() - mBar->height() - margin);
    mBar->move(x, y);
    mBar->raise();
}

void UBReadingMode::updateToolState()
{
    if (!mBar || !mEnabled)
    {
        return;
    }

    UBDrawingController* drawing = UBDrawingController::drawingController();
    const bool locked = drawing->isCanvasLocked();
    mBar->setHighlightEnabled(!locked);
    mBar->setHighlightChecked(!locked && drawing->stylusTool() == UBStylusTool::Highlight);
}

void UBReadingMode::setHighlightActive(bool active)
{
    if (!mEnabled)
    {
        return;
    }

    UBDrawingController* drawing = UBDrawingController::drawingController();

    if (active && !drawing->isCanvasLocked())
    {
        drawing->setStylusTool(UBStylusTool::Highlight);
    }
    else
    {
        drawing->setStylusTool(UBStylusTool::Hand);
    }
}

QWidget* UBReadingMode::pagesSidebar() const
{
    UBBoardController* board = UBApplication::boardController;

    if (!board || !board->controlLayout())
    {
        return nullptr;
    }

    QHBoxLayout* layout = board->controlLayout();

    for (int i = 0; i < layout->count(); ++i)
    {
        if (auto sidebar = qobject_cast<UBPagesSidebar*>(layout->itemAt(i)->widget()))
        {
            return sidebar;
        }
    }

    return nullptr;
}
