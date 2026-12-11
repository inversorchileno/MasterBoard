/*
 * Copyright (C) 2015-2022 Département de l'Instruction Publique (DIP-SEM)
 *
 * Copyright (C) 2013 Open Education Foundation
 *
 * Copyright (C) 2010-2013 Groupement d'Intérêt Public pour
 * l'Education Numérique en Afrique (GIP ENA)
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


#ifndef UBGRAPHICSSCENE_H_
#define UBGRAPHICSSCENE_H_

#include <functional>
#include <QtGui>
#include <optional>

#include "frameworks/UBCoreGraphicsScene.h"

#include "core/UB.h"

#include "UBItem.h"

class UBGraphicsPixmapItem;
class UBGraphicsSvgItem;
class UBGraphicsPolygonItem;
class UBGraphicsStrokesGroup;
class UBGraphicsMediaItem;
class UBGraphicsWidgetItem;
class UBGraphicsW3CWidgetItem;
class UBGraphicsAppleWidgetItem;
class UBToolWidget;
class UBGraphicsPDFItem;
class UBGraphicsTextItem;
class UBGraphicsRuler;
class UBGraphicsProtractor;
class UBGraphicsCompass;
class UBDocumentProxy;
class UBGraphicsCurtainItem;
class UBGraphicsStroke;
class UBMagnifierParams;
class UBMagnifier;
class UBGraphicsCache;
class UBGraphicsGroupContainerItem;
class UBSelectionFrame;
class UBBoardView;

const double PI = 4.0 * atan(1.0);

class UBZLayerController : public QObject
{
    Q_OBJECT

public:
    struct ItemLayerTypeData {
        ItemLayerTypeData() : bottomLimit(0), topLimit(0), curValue(0), incStep(1) {;}
        ItemLayerTypeData(qreal bot, qreal top, qreal increment = 1) : bottomLimit(bot), topLimit(top), curValue(bot), incStep(increment) {;}
        qreal bottomLimit; //bottom bound of the layer
        qreal topLimit;//top bound of the layer
        qreal curValue;//current value of variable
        qreal incStep;//incremental step
    };

    enum moveDestination {
        up
        , down
        , top
        , bottom
    };

    typedef QMap<itemLayerType::Enum, ItemLayerTypeData> ScopeMap;

    UBZLayerController(QGraphicsScene *scene);

    qreal getBottomLimit(itemLayerType::Enum key) const {return scopeMap.value(key).bottomLimit;}
    qreal getTopLimit(itemLayerType::Enum key) const {return scopeMap.value(key).topLimit;}
    bool validLayerType(itemLayerType::Enum key) const {return scopeMap.contains(key);}

    static qreal errorNum() {return errorNumber;}

    qreal generateZLevel(itemLayerType::Enum key);
    qreal generateZLevel(QGraphicsItem *item);

    qreal changeZLevelTo(QGraphicsItem *item, moveDestination dest);
    itemLayerType::Enum typeForData(QGraphicsItem *item) const;
    void setLayerType(QGraphicsItem *pItem, itemLayerType::Enum pNewType);
    void shiftStoredZValue(QGraphicsItem *item, qreal zValue);

    bool zLevelAvailable(QGraphicsItem* item);

private:
    ScopeMap scopeMap;
    static qreal errorNumber;
    QGraphicsScene *mScene;
};

class UBGraphicsLaserTrail;
class UBGraphicsShapePreview;
struct UBShapePart;
struct UBShapeStyle;

class UBGraphicsScene: public UBCoreGraphicsScene, public UBItem, public std::enable_shared_from_this<UBGraphicsScene>
{
    Q_OBJECT

    public:

    enum clearCase {
        clearItemsAndAnnotations = 0
        , clearAnnotations
        , clearItems
        , clearBackground
    };

    //        tmp stub for divide addings scene objects from undo mechanism implementation
        void enableUndoRedoStack(){mUndoRedoStackEnabled = true;}
        void setURStackEnable(bool enable){mUndoRedoStackEnabled = enable;}
        bool isURStackIsEnabled(){return mUndoRedoStackEnabled;}

        UBGraphicsScene(std::shared_ptr<UBDocumentProxy>document, bool enableUndoRedoStack = true);
        virtual ~UBGraphicsScene();

        virtual UBItem* deepCopy() const;

        virtual void copyItemParameters(UBItem *copy) const {Q_UNUSED(copy);}

        std::shared_ptr<UBGraphicsScene> sceneDeepCopy() const;

        void clearContent(clearCase pCase = clearItemsAndAnnotations);
        void saveWidgetSnapshots();

        bool inputDevicePress(const QPointF& scenePos, const qreal& pressure = 1.0, Qt::KeyboardModifiers modifiers = Qt::NoModifier);
        bool inputDeviceMove(const QPointF& scenePos, const qreal& pressure = 1.0, Qt::KeyboardModifiers modifiers = Qt::NoModifier);
        bool inputDeviceRelease(int tool = -1, Qt::KeyboardModifiers modifiers = Qt::NoModifier);

        /** @brief Returns true for the tools that draw a shape: arrow, rectangle, ellipse and underline. */
        static bool isShapeTool(int tool);

        /** @brief Whether a polyline is being drawn, corner by corner. */
        bool isDrawingPolyline() const { return !mPolyline.isEmpty(); }

        /** @brief Ends the polyline being drawn at its last corner clicked. */
        void finishPolyline();

        /** @brief Drops the polyline being drawn. */
        void cancelPolyline();

        void leaveEvent (QEvent* event);

        void addItem(QGraphicsItem* item);
        void removeItem(QGraphicsItem* item);

        void addItems(const QSet<QGraphicsItem*>& item);
        void removeItems(const QSet<QGraphicsItem*>& item);

        UBGraphicsWidgetItem* addWidget(const QUrl& pWidgetUrl, const QPointF& pPos = QPointF(0, 0));
        UBGraphicsAppleWidgetItem* addAppleWidget(const QUrl& pWidgetUrl, const QPointF& pPos = QPointF(0, 0));
        UBGraphicsW3CWidgetItem* addW3CWidget(const QUrl& pWidgetUrl, const QPointF& pPos = QPointF(0, 0));
        void addGraphicsWidget(UBGraphicsWidgetItem* graphicsWidget, const QPointF& pPos = QPointF(0, 0));

        UBGraphicsMediaItem* addMedia(const QUrl& pMediaFileUrl, bool shouldPlayAsap, const QPointF& pPos = QPointF(0, 0));
        UBGraphicsMediaItem* addVideo(const QUrl& pVideoFileUrl, bool shouldPlayAsap, const QPointF& pPos = QPointF(0, 0));
        UBGraphicsMediaItem* addAudio(const QUrl& pAudioFileUrl, bool shouldPlayAsap, const QPointF& pPos = QPointF(0, 0));
        UBGraphicsSvgItem* addSvg(const QUrl& pSvgFileUrl, const QPointF& pPos = QPointF(0, 0), const QByteArray pData = QByteArray());
        UBGraphicsTextItem* addText(const QString& pString, const QPointF& pTopLeft = QPointF(0, 0));

        UBGraphicsTextItem*  addTextWithFont(const QString& pString, const QPointF& pTopLeft = QPointF(0, 0)
                , int pointSize = -1, const QString& fontFamily = "", bool bold = false, bool italic = false);
        UBGraphicsTextItem* addTextHtml(const QString &pString = QString(), const QPointF& pTopLeft = QPointF(0, 0));

        UBGraphicsGroupContainerItem *createGroup(QList<QGraphicsItem*> items);
        void addGroup(UBGraphicsGroupContainerItem *groupItem);

        QGraphicsItem* setAsBackgroundObject(QGraphicsItem* item, bool pAdaptTransformation = false, bool expand = false);
        void unsetBackgroundObject();

        QGraphicsItem* backgroundObject() const
        {
            return mBackgroundObject;
        }

        bool isBackgroundObject(const QGraphicsItem* item) const
        {
            return item == mBackgroundObject;
        }

        QGraphicsItem* scaleToFitDocumentSize(QGraphicsItem* item, bool center = false, int margin = 0, bool expand = false);

        QRectF normalizedSceneRect(qreal ratio = -1.0);

        QGraphicsItem *itemForUuid(QUuid uuid);

        void moveTo(const QPointF& pPoint);
        void drawLineTo(const QPointF& pEndPoint, const qreal& pWidth, bool bLineStyle);
        void drawLineTo(const QPointF& pEndPoint, const qreal& pStartWidth, const qreal& endWidth, bool bLineStyle);
        void eraseLineTo(const QPointF& pEndPoint, const qreal& pWidth);
        void drawArcTo(const QPointF& pCenterPoint, qreal pSpanAngle);
        void drawCurve(const QList<QPair<QPointF, qreal> > &points);
        void drawCurve(const QList<QPointF>& points, qreal startWidth, qreal endWidth);

        bool isEmpty() const;

        void setDocument(std::shared_ptr<UBDocumentProxy> pDocument);

        std::shared_ptr<UBDocumentProxy> document() const
        {
            return mDocument;
        }

        bool isDarkBackground() const
        {
            return mDarkBackground;
        }

        bool isLightBackground() const
        {
            return !mDarkBackground;
        }

        UBPageBackground pageBackground() const
        {
            return mPageBackground;
        }

        /** @brief The color of the page: the chosen one, or else white or black. */
        QColor backgroundColor() const;

        /** @brief True when a color was chosen for the page instead of white or black. */
        bool hasCustomBackgroundColor() const
        {
            return mBackgroundColor.isValid();
        }

        /**
         * @brief Gives the page this color, or back plain white or black for an
         * invalid color. A dark color makes the page dark for the strokes.
         */
        void setBackgroundColor(const QColor& color);

        int backgroundGridSize() const
        {
            return mBackgroundGridSize;
        }

        bool intermediateLines() const
        {
            return mIntermediateLines;
        }

        bool hasBackground()
        {
            return (mBackgroundObject != 0);
        }

        void addRuler(QPointF center);
        void addAxes(QPointF center);
        void addProtractor(QPointF center);
        void addCompass(QPointF center);
        void addTriangle(QPointF center);
        void addMagnifier(UBMagnifierParams params);

        void addMask(const QPointF &center = QPointF());
        void addCache();
        UBGraphicsCache* graphicsCache();

        bool isSnapping() const;
        QPointF snap(const QPointF& point, double* force = nullptr, std::optional<QPointF> proposedPoint = {}, QPointF* gridSnapPoint = nullptr) const;
        QPointF snap(const std::vector<QPointF>& corners, int* snapIndex = nullptr) const;
        QPointF snap(const QRectF& rect, Qt::Corner* corner = nullptr) const;
        static QRectF itemRect(const QGraphicsItem* item);

        class SceneViewState
        {
            public:
                SceneViewState()
                {
                }

                SceneViewState(qreal pZoomFactor, int pHorizontalPosition, int pVerticalPostition, QPointF sceneCenter = QPointF(), bool pHasSceneCenter = false)// 1595/1605
                    : zoomFactor{pZoomFactor}
                    , horizontalPosition{pHorizontalPosition}
                    , verticalPostition{pVerticalPostition}
                    , mLastSceneCenter{sceneCenter}
                    , hasSceneCenter{pHasSceneCenter}
                {
                }

                qreal zoomFactor{1};
                int horizontalPosition{0};
                int verticalPostition{0};
                QPointF mLastSceneCenter{};
                bool hasSceneCenter{false};
        };

        SceneViewState viewState() const
        {
            return mViewState;
        }

        void setViewState(const SceneViewState& pViewState)
        {
            mViewState = pViewState;
        }

        virtual void setRenderingQuality(UBItem::RenderingQuality pRenderingQuality, UBItem::CacheBehavior cacheBehavior);

        QList<QUrl> relativeDependenciesOfItem(QGraphicsItem* item) const;
        QList<QUrl> relativeDependencies() const;

        /** @brief Without its background, to draw only what is on it, as the ink beyond its page. */
        void setDrawsBackground(bool draws) { mDrawsBackground = draws; }

        /** @brief The groups of lines finished by the last release of the pen, given once. */
        QList<UBGraphicsStrokesGroup*> takeFinishedStrokes();

        /**
         * @brief Called when lines are finished, right after their undo step
         * is pushed and inside the same undo macro: the board cuts there
         * the parts that cross onto another page, whose own undo steps then
         * belong to the same Undo.
         */
        static void setStrokesFinishedHandler(std::function<void()> handler);

        QSize nominalSize();

        QSize sceneSize();
        QSizeF sceneSizeF() const;

        void setNominalSize(const QSize& pSize);

        void setNominalSize(int pWidth, int pHeight);

        qreal changeZLevelTo(QGraphicsItem *item, UBZLayerController::moveDestination dest, bool addUndo=false);

        enum RenderingContext
        {
            Screen = 0, NonScreen, PdfExport, Podcast
        };

        void setRenderingContext(RenderingContext pRenderingContext)
        {
            mRenderingContext = pRenderingContext;
        }

        RenderingContext renderingContext() const
        {
            return mRenderingContext;
        }

        QSet<QGraphicsItem*> tools(){ return mTools;}

        void registerTool(QGraphicsItem* item)
        {
            mTools << item;
        }

        const QPointF& previousPoint()
        {
            return mPreviousPoint;
        }

        void setSelectedZLevel(QGraphicsItem *item);
        void setOwnZlevel(QGraphicsItem *item);

        static QUuid getPersonalUuid(QGraphicsItem *item);

        UBGraphicsPolygonItem* polygonToPolygonItem(const QPolygonF pPolygon);
        void clearSelectionFrame();
        UBBoardView *controlView();
        void notifyZChanged(QGraphicsItem *item, qreal zValue);
        void deselectAllItemsExcept(QGraphicsItem* graphicsItem);

        QRectF annotationsBoundingRect() const;

public slots:
        void updateSelectionFrame();
        void updateSelectionFrameWrapper(int);
        void initStroke();
        void hideTool();

        void setBackground(bool pIsDark, UBPageBackground pBackground);
        void setBackgroundZoomFactor(qreal zoom);
        qreal backgroundZoomFactor() const { return mZoomFactor; }
        void setBackgroundGridSize(int pSize);
        void setIntermediateLines(bool checked);
        void setDrawingMode(bool bModeDesktop);
        void deselectAllItems();

        UBGraphicsPixmapItem* addPixmap(const QPixmap& pPixmap,
            QGraphicsItem* replaceFor,
            const QPointF& pPos = QPointF(0,0),
            qreal scaleFactor = 1.0,
            bool pUseAnimation = false,
            bool useProxyForDocumentPath = false);

        UBGraphicsPixmapItem* addImage(QByteArray pData,
            QGraphicsItem* replaceFor,
            const QPointF& pPos = QPointF(0,0),
            qreal scaleFactor = 1.0,
            bool pUseAnimation = false,
            bool useProxyForDocumentPath = false);

        void textUndoCommandAdded(UBGraphicsTextItem *textItem);

        void setToolCursor(int tool);

        void selectionChangedProcessing();
        void moveMagnifier();
        void moveMagnifier(QPoint newPos, bool forceGrab = false);
        void closeMagnifier();
        void zoomInMagnifier();
        void zoomOutMagnifier();
        void changeMagnifierMode(int mode);
        void resizedMagnifier(qreal newPercent);

        void stylusToolChanged(int tool, int previousTool);

        void controlViewportChanged();

signals:
        void zoomChanged(qreal zoomFactor);

    protected:

        UBGraphicsPolygonItem* lineToPolygonItem(const QLineF& pLine, const qreal& pWidth);
        UBGraphicsPolygonItem* lineToPolygonItem(const QLineF &pLine, const qreal &pStartWidth, const qreal &pEndWidth);

        UBGraphicsPolygonItem* arcToPolygonItem(const QLineF& pStartRadius, qreal pSpanAngle, qreal pWidth);
        UBGraphicsPolygonItem* curveToPolygonItem(const QList<QPair<QPointF, qreal> > &points);
        UBGraphicsPolygonItem* curveToPolygonItem(const QList<QPointF> &points, qreal startWidth, qreal endWidth);
        void addPolygonItemToCurrentStroke(UBGraphicsPolygonItem* polygonItem);

        void initPolygonItem(UBGraphicsPolygonItem*);

        void drawEraser(const QPointF& pEndPoint, bool pressed = true);
        void redrawEraser(bool pressed);
        void hideEraser();
        void drawPointer(const QPointF& pEndPoint, bool isFirstDraw = false);
        void startLaserTrail(const QPointF& point);
        UBShapeStyle shapeStyle(int tool) const;
        void finishShape();
        void addShape(const QList<UBShapePart>& parts);
        void showPolyline();
        void addOrEditNote(const QPointF& position);

        /** @brief Puts the current stamp of the stamp tool on the page, centered on the position. */
        void addEmoji(const QPointF& position);
        void addStamp(const QPointF& position);

        /** @brief Takes away the stamp at the position, if there is one. */
        void removeStampAt(const QPointF& position);

        /** @brief Puts a quick note, an attached file or a sound on the page, or opens the one clicked. */
        void addPageMark(int tool, const QPointF& position);
        qreal strokeWidth(int tool, qreal pressure, std::optional<QLineF> direction) const;
        QList<UBGraphicsPolygonItem*> polygonsOfSameStroke(UBGraphicsPolygonItem* polygon) const;
        void drawMarkerCircle(const QPointF& pEndPoint);
        void drawPenCircle(const QPointF& pEndPoint);
        void hideMarkerCircle();
        void hidePenCircle();
        void DisposeMagnifierQWidgets();


        virtual void keyReleaseEvent(QKeyEvent * keyEvent);

        void recolorAllItems();

        virtual void drawItems (QPainter * painter, int numItems,
                               QGraphicsItem * items[], const QStyleOptionGraphicsItem options[], QWidget * widget = 0);

        QGraphicsItem* rootItem(QGraphicsItem* item) const;

        virtual void drawBackground(QPainter *painter, const QRectF &rect);


    private:
        void setDocumentUpdated();
        void updateBackground();
        void createEraiser();
        void createPointer();
        void createLaserTrail();
        void createShapePreview();
        void createMarkerCircle();
        void createPenCircle();
        void updateEraserColor();
        void updateMarkerCircleColor();
        void updatePenCircleColor();
        bool hasTextItemWithFocus(UBGraphicsGroupContainerItem* item);
        void simplifyCurrentStroke();
        /** @brief Puts this stroke, drawn again from the current one, in its place. */
        bool replaceCurrentStroke(UBGraphicsStroke* redrawn);

        /** @brief The top and bottom, in the scene, of the line of text of the PDF at this point. */
        bool textLineAt(const QPointF& scenePos, qreal* top, qreal* bottom) const;

        qreal mFittedHighlightHeight{0};

        /** @brief Follows the speed of the pen, for the width of a ballpoint pen. */
        void updateSpeedFactor(const QPointF& scenePos);

        qreal mSpeedFactor{1.0};
        QElapsedTimer mSpeedClock;
        QPointF mSpeedPosition;

        // Where the pen was last, even if too close to the last point of the stroke to be kept.
        QPair<QPointF, qreal> mLastStrokePosition;
        bool recognizeCurrentStroke();

        QGraphicsEllipseItem* mEraser;
        QGraphicsEllipseItem* mPointer; // "laser" pointer
        UBGraphicsLaserTrail* mLaserTrail{nullptr};
        UBGraphicsShapePreview* mShapePreview{nullptr};
        int mShapeTool{-1};     // the shape being drawn, or -1
        QPointF mShapeStart;
        QPointF mShapeEnd;
        QPolygonF mPolyline;            // the corners of the polyline being drawn, the last one following the pointer
        bool mPolylineDragging{false};  // the button is held on the last corner
        bool mNotePending{false};
        bool mEmojiPending{false};
        bool mStampPending{false};
        int mPendingMarkTool{-1};
        QPointF mNotePosition;
        QGraphicsEllipseItem* mMarkerCircle; // dotted circle around marker
        QGraphicsEllipseItem* mPenCircle; // dotted circle around pen

        QSet<QGraphicsItem*> mAddedItems;
        QList<UBGraphicsStrokesGroup*> mFinishedStrokes;
        QSet<QGraphicsItem*> mRemovedItems;

        std::shared_ptr<UBDocumentProxy> mDocument;

        bool mDarkBackground;
        QColor mBackgroundColor;
        UBPageBackground mPageBackground;
        int mBackgroundGridSize;
        bool mIntermediateLines;

        bool mIsDesktopMode;
        qreal mZoomFactor;

        QGraphicsItem* mBackgroundObject;

        QPointF mPreviousPoint;
        qreal mPreviousWidth;
        qreal mDistanceFromLastStrokePoint;
        QPointF mCurrentPoint;

        QList<UBGraphicsPolygonItem*> mPreviousPolygonItems;

        SceneViewState mViewState;

        bool mInputDeviceIsPressed;

        QSet<QGraphicsItem*> mTools;

        UBGraphicsPolygonItem *mArcPolygonItem;

        QSize mNominalSize;

        RenderingContext mRenderingContext;

        UBGraphicsStroke* mCurrentStroke;

        int mItemCount;

        bool mHasCache;
        //        tmp stub for divide addings scene objects from undo mechanism implementation
        bool mUndoRedoStackEnabled;

        UBMagnifier *magniferControlViewWidget;
        UBMagnifier *magniferDisplayViewWidget;

        UBZLayerController *mZLayerController;
        UBGraphicsPolygonItem* mpLastPolygon;
        UBGraphicsPolygonItem* mTempPolygon;

        bool mDrawWithCompass;
        UBGraphicsPolygonItem *mCurrentPolygon;
        UBSelectionFrame *mSelectionFrame;

        UBGraphicsCache* mGraphicsCache;

        bool mDrawsBackground{true};
};



#endif /* UBGRAPHICSSCENE_H_ */
