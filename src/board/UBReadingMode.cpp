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
#include <QBoxLayout>
#include <QCheckBox>
#include <QColor>
#include <QEvent>
#include <QFrame>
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
#include "gui/UBBarStyle.h"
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
    const QString sReadingBarEdgeKey = QStringLiteral("App/LibertyBoardReadingBarEdge");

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

    QIcon readAloudBarIcon(bool lightSurface)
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
        painter.setBrush(lightSurface ? QColor("#2a62bd") : QColor("#6ea8fe"));
        painter.drawPath(speaker);

        QPen wavePen(lightSurface ? QColor("#2b303a") : QColor("#f0f0f0"), 1.6, Qt::SolidLine, Qt::RoundCap);
        painter.setPen(wavePen);
        painter.setBrush(Qt::NoBrush);
        painter.drawArc(QRectF(10.0, 6.2, 5.2, 7.6), -50 * 16, 100 * 16);
        painter.drawArc(QRectF(11.6, 3.8, 7.0, 12.4), -50 * 16, 100 * 16);
        return QIcon(pixmap);
    }

    QIcon exitBarIcon(bool lightSurface)
    {
        QPixmap pixmap(16, 16);
        pixmap.fill(Qt::transparent);
        QPainter painter(&pixmap);
        painter.setRenderHint(QPainter::Antialiasing);
        QPen pen(lightSurface ? QColor("#2b303a") : QColor("#f0f0f0"), 1.8, Qt::SolidLine, Qt::RoundCap);
        painter.setPen(pen);
        painter.drawLine(4, 4, 12, 12);
        painter.drawLine(12, 4, 4, 12);
        return QIcon(pixmap);
    }

    bool isLightBarStyle()
    {
        const QColor inner(UBSettings::settings()->barInnerColor->get().toString());
        return inner.isValid() && inner.lightness() > 145;
    }

    QString colorSettingName(const QColor& color)
    {
        return color.isValid() ? color.name(QColor::HexRgb) : QString();
    }

    bool isValidEdge(int edge)
    {
        return edge == Qt::TopEdge || edge == Qt::BottomEdge
               || edge == Qt::LeftEdge || edge == Qt::RightEdge;
    }

    int closestEdgeForPoint(const QRect& area, const QPoint& center)
    {
        const qreal w = qMax(1, area.width());
        const qreal h = qMax(1, area.height());
        const qreal dLeft = qMax<qreal>(0.0, center.x() - area.left()) / w;
        const qreal dRight = qMax<qreal>(0.0, area.right() - center.x()) / w;
        const qreal dTop = qMax<qreal>(0.0, center.y() - area.top()) / h;
        const qreal dBottom = qMax<qreal>(0.0, area.bottom() - center.y()) / h;

        int edge = Qt::BottomEdge;
        qreal best = dBottom;

        if (dTop < best)
        {
            best = dTop;
            edge = Qt::TopEdge;
        }

        if (dLeft < best)
        {
            best = dLeft;
            edge = Qt::LeftEdge;
        }

        if (dRight < best)
        {
            edge = Qt::RightEdge;
        }

        return edge;
    }
}

/**
 * @brief Subtle 6-dot drag grip on the reading bar so the user can see and
 * grab it to dock the bar on any edge of the screen.
 */
class UBReadingGrip : public QWidget
{
public:
    explicit UBReadingGrip(QWidget* parent = nullptr)
        : QWidget(parent)
    {
        setCursor(Qt::SizeAllCursor);
        setToolTip(UBReadingMode::tr("Drag to move the bar to any edge"));
        setOrientation(Qt::Horizontal);
    }

    void setOrientation(Qt::Orientation orientation)
    {
        mOrientation = orientation;

        if (orientation == Qt::Horizontal)
        {
            setFixedSize(12, 24);
        }
        else
        {
            setFixedSize(28, 12);
        }

        update();
    }

    void setLightSurface(bool light)
    {
        mLightSurface = light;
        update();
    }

protected:
    void paintEvent(QPaintEvent*) override
    {
        QPainter painter(this);
        painter.setRenderHint(QPainter::Antialiasing);
        painter.setPen(Qt::NoPen);
        painter.setBrush(mLightSurface ? QColor(45, 50, 60, 145) : QColor(235, 235, 235, 140));

        if (mOrientation == Qt::Horizontal)
        {
            for (int row = 0; row < 3; ++row)
            {
                for (int col = 0; col < 2; ++col)
                {
                    painter.drawEllipse(QPointF(4.0 + col * 4.0, 6.0 + row * 6.0), 1.3, 1.3);
                }
            }
        }
        else
        {
            for (int row = 0; row < 2; ++row)
            {
                for (int col = 0; col < 3; ++col)
                {
                    painter.drawEllipse(QPointF(8.0 + col * 6.0, 4.0 + row * 4.0), 1.3, 1.3);
                }
            }
        }
    }

private:
    Qt::Orientation mOrientation{Qt::Horizontal};
    bool mLightSurface{false};
};

/**
 * @brief Compact popup beside the reading bar for choosing the highlight color,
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
 * @brief Discreet floating pill bar in Reading mode: movable to any of the
 * four edges (adapting between horizontal and vertical), compatible with
 * UBBarStyle automatic hiding, with page indicator, read aloud controls,
 * text highlight toggle + options, tone switcher and exit button.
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

        mLayout = new QBoxLayout(QBoxLayout::LeftToRight, this);
        mLayout->setContentsMargins(10, 6, 12, 6);
        mLayout->setSpacing(6);

        mGrip = new UBReadingGrip(this);
        mLayout->addWidget(mGrip, 0, Qt::AlignCenter);

        // Page navigation and editable "current / total" indicator.
        mPrevPage = new QToolButton(this);
        mPrevPage->setToolTip(UBReadingMode::tr("Previous page"));
        mPrevPage->setFixedSize(26, 26);

        mPageInput = new QLineEdit(this);
        mPageInput->setAlignment(Qt::AlignCenter);
        mPageInput->setFixedSize(44, 24);
        mPageInput->setValidator(new QIntValidator(1, 99999, mPageInput));
        mPageInput->setToolTip(UBReadingMode::tr("Type a page number and press Enter"));

        mPageTotal = new QLabel(this);
        mPageTotal->setAlignment(Qt::AlignCenter);

        mNextPage = new QToolButton(this);
        mNextPage->setToolTip(UBReadingMode::tr("Next page"));
        mNextPage->setFixedSize(26, 26);

        mLayout->addWidget(mPrevPage, 0, Qt::AlignCenter);
        mLayout->addWidget(mPageInput, 0, Qt::AlignCenter);
        mLayout->addWidget(mPageTotal, 0, Qt::AlignCenter);
        mLayout->addWidget(mNextPage, 0, Qt::AlignCenter);
        mLayout->addWidget(addDivider(), 0, Qt::AlignCenter);

        // Read aloud controls: compact Play/Pause, plus Stop and Next page while active.
        mReadPlayPause = new QToolButton(this);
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

        mLayout->addWidget(mReadPlayPause, 0, Qt::AlignCenter);
        mLayout->addWidget(mReadStop, 0, Qt::AlignCenter);
        mLayout->addWidget(mReadNext, 0, Qt::AlignCenter);
        mLayout->addWidget(addDivider(), 0, Qt::AlignCenter);

        // Text highlight toggle + compact options popup.
        mHighlightButton = new QToolButton(this);
        mHighlightButton->setCheckable(true);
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

        mLayout->addWidget(mHighlightButton, 0, Qt::AlignCenter);
        mLayout->addWidget(mHighlightOptionsButton, 0, Qt::AlignCenter);
        mLayout->addWidget(addDivider(), 0, Qt::AlignCenter);

        // Reading tone cycle: Sepia -> Dark -> Normal.
        mToneButton = new QToolButton(this);
        mToneButton->setIconSize(QSize(18, 18));
        mToneButton->setFixedHeight(28);
        mToneButton->setToolTip(UBReadingMode::tr("Switch reading tone: Sepia, Dark or Normal"));

        mLayout->addWidget(mToneButton, 0, Qt::AlignCenter);
        mLayout->addWidget(addDivider(), 0, Qt::AlignCenter);

        // Exit Reading mode.
        mExitButton = new QToolButton(this);
        mExitButton->setIcon(exitBarIcon(isLightBarStyle()));
        mExitButton->setIconSize(QSize(14, 14));
        mExitButton->setText(UBReadingMode::tr("Exit"));
        mExitButton->setToolTip(UBReadingMode::tr("Exit reading mode (Esc)"));
        mExitButton->setFixedHeight(28);
        mLayout->addWidget(mExitButton, 0, Qt::AlignCenter);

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

        // Follow Customize > Bar style changes live, like the board and desktop bars.
        UBSettings* settings = UBSettings::settings();

        for (UBSetting* setting : { settings->barInnerColor, settings->barOuterColor, settings->barOpacity, settings->barRoundness })
        {
            QObject::connect(setting, &UBSetting::changed, this, [this]() { applyBarStyle(); });
        }

        updateHighlightIcon();
        applyBarStyle();
        updateReadAloud();
        updatePage();
        setEdge(UBReadingMode::barEdge());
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

    void setOnEdgeDropped(std::function<void(int)> callback)
    {
        mOnEdgeDropped = std::move(callback);
    }

    void setEdge(int edge)
    {
        mEdge = isValidEdge(edge) ? edge : Qt::BottomEdge;
        const bool vertical = (mEdge == Qt::LeftEdge || mEdge == Qt::RightEdge);

        mLayout->setDirection(vertical ? QBoxLayout::TopToBottom : QBoxLayout::LeftToRight);
        mLayout->setContentsMargins(vertical ? 9 : 13, vertical ? 12 : 8, vertical ? 9 : 14, vertical ? 12 : 8);
        mLayout->setSpacing(vertical ? 5 : 6);
        mGrip->setOrientation(vertical ? Qt::Vertical : Qt::Horizontal);

        mPrevPage->setText(vertical ? QStringLiteral("\u25B2") : QStringLiteral("\u25C0"));
        mNextPage->setText(vertical ? QStringLiteral("\u25BC") : QStringLiteral("\u25B6"));
        mPageInput->setFixedWidth(vertical ? 38 : 44);

        const Qt::ToolButtonStyle style = vertical ? Qt::ToolButtonIconOnly : Qt::ToolButtonTextBesideIcon;
        mReadPlayPause->setToolButtonStyle(style);
        mHighlightButton->setToolButtonStyle(style);
        mToneButton->setToolButtonStyle(style);
        mExitButton->setToolButtonStyle(vertical ? Qt::ToolButtonIconOnly : Qt::ToolButtonTextOnly);

        mHighlightOptionsButton->setToolButtonStyle(vertical ? Qt::ToolButtonIconOnly : Qt::ToolButtonTextBesideIcon);

        for (QFrame* divider : mDividers)
        {
            divider->setFixedSize(vertical ? QSize(24, 1) : QSize(1, 20));
        }

        adjustSize();
    }

    int edge() const
    {
        return mEdge;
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
            mReadPlayPause->setIcon(readAloudBarIcon(isLightBarStyle()));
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

    void applyBarStyle()
    {
        const bool light = isLightBarStyle();
        const QString text = light ? QStringLiteral("#1f232b") : QStringLiteral("#f0f2f5");
        const QString border = light ? QStringLiteral("rgba(30, 35, 45, 70)") : QStringLiteral("rgba(255, 255, 255, 55)");
        const QString hover = light ? QStringLiteral("rgba(0, 0, 0, 26)") : QStringLiteral("rgba(255, 255, 255, 36)");
        const QString checked = light ? QStringLiteral("rgba(61, 123, 217, 65)") : QStringLiteral("rgba(95, 148, 232, 105)");
        const QString inputBg = light ? QStringLiteral("rgba(255, 255, 255, 220)") : QStringLiteral("rgba(18, 20, 26, 210)");
        const QString divider = light ? QStringLiteral("rgba(30, 35, 45, 55)") : QStringLiteral("rgba(255, 255, 255, 50)");
        const QString disabled = light ? QStringLiteral("rgba(90, 95, 105, 115)") : QStringLiteral("rgba(180, 180, 180, 110)");

        setStyleSheet(QStringLiteral(
            "#readingBar { background: transparent; border: none; }"
            "#readingBar QLabel { color: %1; background: transparent; font-size: 12px; }"
            "#readingBar QLineEdit { background: %5; color: %1; border: 1px solid %2; border-radius: 5px; padding: 0px 4px; font-size: 12px; }"
            "#readingBar QToolButton { color: %1; background: transparent; border: none; border-radius: 8px; padding: 2px 7px; font-size: 12px; }"
            "#readingBar QToolButton:hover { background: %3; }"
            "#readingBar QToolButton:checked { background: %4; border: 1px solid %2; }"
            "#readingBar QToolButton:disabled { color: %7; }"
            "#readingBarDivider { background: %6; border: none; }")
            .arg(text, border, hover, checked, inputBg, divider, disabled));

        mGrip->setLightSurface(light);
        mExitButton->setIcon(exitBarIcon(light));

        if (!UBReadAloud::instance()->isReading() && !UBReadAloud::instance()->isPaused())
        {
            mReadPlayPause->setIcon(readAloudBarIcon(light));
        }

        update();
    }

    void applyTone(UBReadingMode::Tone tone)
    {
        QString toneLabel;

        switch (tone)
        {
            case UBReadingMode::Tone::Sepia:
                toneLabel = UBReadingMode::tr("Sepia");
                break;
            case UBReadingMode::Tone::Dark:
                toneLabel = UBReadingMode::tr("Dark");
                break;
            case UBReadingMode::Tone::Normal:
                toneLabel = UBReadingMode::tr("Normal");
                break;
        }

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
    // Painted with UBBarStyle::paint so colors, border, opacity and roundness match the other bars.
    void paintEvent(QPaintEvent*) override
    {
        QPainter painter(this);
        UBBarStyle::paint(painter, rect(), 5);
    }

    // Dragging the grip or bar frame moves the bar and snaps it to any edge on release.
    void mousePressEvent(QMouseEvent* event) override
    {
        if (event->button() == Qt::LeftButton)
        {
            mPressGlobal = event->globalPosition().toPoint();
            mStartPos = pos();
            mDragging = false;
            mPressHeld = true;
            setCursor(Qt::ClosedHandCursor);
        }

        event->accept();
    }

    void mouseMoveEvent(QMouseEvent* event) override
    {
        if (!mPressHeld || !(event->buttons() & Qt::LeftButton))
        {
            event->accept();
            return;
        }

        const QPoint delta = event->globalPosition().toPoint() - mPressGlobal;

        if (!mDragging && delta.manhattanLength() >= 6)
        {
            mDragging = true;
            hideHighlightPopup();
        }

        if (mDragging && parentWidget())
        {
            const QRect bounds = parentWidget()->rect();
            const int x = qBound(4, mStartPos.x() + delta.x(), qMax(4, bounds.width() - width() - 4));
            const int y = qBound(4, mStartPos.y() + delta.y(), qMax(4, bounds.height() - height() - 4));
            move(x, y);
        }

        event->accept();
    }

    void mouseReleaseEvent(QMouseEvent* event) override
    {
        if (mPressHeld)
        {
            mPressHeld = false;
            unsetCursor();

            if (mDragging && parentWidget())
            {
                mDragging = false;
                const int chosenEdge = closestEdgeForPoint(parentWidget()->rect(), geometry().center());

                if (mOnEdgeDropped)
                {
                    mOnEdgeDropped(chosenEdge);
                }
            }
        }

        event->accept();
    }

private:
    QFrame* addDivider()
    {
        auto line = new QFrame(this);
        line->setObjectName("readingBarDivider");
        line->setFixedSize(1, 20);
        mDividers.append(line);
        return line;
    }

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

        const QRect buttonGlobal(mHighlightOptionsButton->mapToGlobal(QPoint(0, 0)), mHighlightOptionsButton->size());
        const QPoint anchor = buttonGlobal.center();
        const int gap = 10;
        QPoint pos;

        switch (mEdge)
        {
            case Qt::TopEdge:
                pos = QPoint(anchor.x() - mHighlightPopup->width() / 2, buttonGlobal.bottom() + gap);
                break;
            case Qt::LeftEdge:
                pos = QPoint(buttonGlobal.right() + gap, anchor.y() - mHighlightPopup->height() / 2);
                break;
            case Qt::RightEdge:
                pos = QPoint(buttonGlobal.left() - mHighlightPopup->width() - gap, anchor.y() - mHighlightPopup->height() / 2);
                break;
            default:
                pos = QPoint(anchor.x() - mHighlightPopup->width() / 2, buttonGlobal.top() - mHighlightPopup->height() - gap);
                break;
        }

        if (QScreen* screen = QApplication::screenAt(anchor))
        {
            const QRect bounds = screen->availableGeometry();
            pos.setX(qBound(bounds.left() + 8, pos.x(), bounds.right() - mHighlightPopup->width() - 8));
            pos.setY(qBound(bounds.top() + 8, pos.y(), bounds.bottom() - mHighlightPopup->height() - 8));
        }

        mHighlightPopup->move(pos);
        mHighlightPopup->show();
    }

    UBReadingMode* mMode{nullptr};
    QBoxLayout* mLayout{nullptr};
    UBReadingGrip* mGrip{nullptr};
    QList<QFrame*> mDividers;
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
    std::function<void(int)> mOnEdgeDropped;
    int mEdge{Qt::BottomEdge};
    bool mPressHeld{false};
    bool mDragging{false};
    QPoint mPressGlobal;
    QPoint mStartPos;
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

int UBReadingMode::barEdge()
{
    const int saved = UBSettings::settings()->value(sReadingBarEdgeKey, static_cast<int>(Qt::BottomEdge)).toInt();
    return isValidEdge(saved) ? saved : static_cast<int>(Qt::BottomEdge);
}

void UBReadingMode::setBarEdge(int edge)
{
    if (!isValidEdge(edge))
    {
        return;
    }

    UBSettings::settings()->setValue(sReadingBarEdgeKey, edge);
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

        mBar->setEdge(barEdge());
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

#ifdef Q_OS_ANDROID
    if (mWasMenuBarVisible)
    {
        mMainWindow->menuBar()->show();
    }
#else
    if (mWasMenuBarVisible && !mMainWindow->isFullScreen())
    {
        mMainWindow->menuBar()->show();
    }
#endif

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
    mBar->setOnEdgeDropped([this](int edge) {
        setBarEdge(edge);
        mBar->setEdge(edge);
        placeBar();
    });
    mBar->hide();

    // Follows the automatic hiding chosen in Customize > Bar style.
    UBBarStyle::watch(mBar);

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
    const int edge = mBar->edge();
    int x = margin;
    int y = margin;

    switch (edge)
    {
        case Qt::TopEdge:
            x = qMax(margin, (view->width() - mBar->width()) / 2);
            y = margin;
            break;
        case Qt::LeftEdge:
            x = margin;
            y = qMax(margin, (view->height() - mBar->height()) / 2);
            break;
        case Qt::RightEdge:
            x = qMax(margin, view->width() - mBar->width() - margin);
            y = qMax(margin, (view->height() - mBar->height()) / 2);
            break;
        default:
            x = qMax(margin, (view->width() - mBar->width()) / 2);
            y = qMax(margin, view->height() - mBar->height() - margin);
            break;
    }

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
