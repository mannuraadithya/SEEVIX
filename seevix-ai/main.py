
import base64
import joblib
import numpy as np
import torch

from pathlib import Path
from io import BytesIO
from datetime import datetime

from PIL import Image, UnidentifiedImageError

from fastapi import FastAPI, HTTPException, UploadFile, File
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

from ultralytics import YOLO

from transformers import (
    BlipProcessor,
    BlipForConditionalGeneration
)


# ==========================================
# SEEVIX - AI ENGINE
# ==========================================

BASE_DIR = Path(__file__).resolve().parent

app = FastAPI(
    title="SEEVIX AI Engine",
    description="AI-powered civic complaint analysis service",
    version="1.1.0"
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[
        "http://127.0.0.1:5500",
        "http://localhost:5500"
    ],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# ==========================================
# TEXT CLASSIFICATION MODEL
# ==========================================

MODEL_PATH = BASE_DIR / "complaint_model.pkl"

text_model = joblib.load(MODEL_PATH)

print("SEEVIX text classification model loaded!")


# ==========================================
# POTHOLE YOLO MODEL
# ==========================================

yolo_model = None


def get_yolo_model():

    global yolo_model

    if yolo_model is None:

        print("Loading SEEVIX pothole YOLO model...")

        model_path = (
            BASE_DIR
            / "runs/detect/runs/detect/seevix_runs/"
            / "pothole_improved/weights/best.pt"
        )

        if not model_path.exists():
            raise FileNotFoundError(
                f"Pothole model not found: {model_path}"
            )

        yolo_model = YOLO(str(model_path))

        print("Pothole YOLO model loaded!")

    return yolo_model


# ==========================================
# STREETLIGHT YOLO MODEL
# ==========================================

streetlight_model = None


def get_streetlight_model():

    global streetlight_model

    if streetlight_model is None:

        print("Loading extended SEEVIX streetlight model...")

        model_path = (
            BASE_DIR
            / "runs/detect/runs/detect/seevix_runs/"
            / "streetlight_yolo11n-2/weights/best.pt"
        )

        if not model_path.exists():
            raise FileNotFoundError(
                f"Streetlight model not found: {model_path}"
            )

        streetlight_model = YOLO(str(model_path))

        print("Extended streetlight YOLO model loaded!")

    return streetlight_model
# ==========================================
# WATER LEAKAGE YOLO MODEL
# ==========================================

waterleak_model = None


def get_waterleak_model():
    global waterleak_model

    if waterleak_model is None:
        print("Loading SEEVIX Water Leakage YOLO11n model...")

        model_path = (
            BASE_DIR
            / "runs/detect/runs/detect/seevix_runs/"
            / "waterleak_yolo11n-4/weights/best.pt"
        )

        if not model_path.exists():
            raise FileNotFoundError(
                f"Water Leakage model not found: {model_path}"
            )

        waterleak_model = YOLO(str(model_path))

        print("Water Leakage YOLO11n model loaded successfully!")

    return waterleak_model


# ==========================================
# WATER LEAKAGE YOLO MODEL
# ==========================================

waterleak_model = None


def get_waterleak_model():
    global waterleak_model

    if waterleak_model is None:
        print("Loading SEEVIX Water Leakage YOLO11n model...")

        model_path = (
            BASE_DIR
            / "runs/detect/runs/detect/seevix_runs/"
            / "waterleak_yolo11n-4/weights/best.pt"
        )

        if not model_path.exists():
            raise FileNotFoundError(
                f"Water Leakage model not found: {model_path}"
            )

        waterleak_model = YOLO(str(model_path))

        print("Water Leakage YOLO11n model loaded successfully!")

    return waterleak_model


# ==========================================
# GARBAGE AND SANITATION YOLO MODEL
# ==========================================

garbage_model = None


def get_garbage_model():
    global garbage_model

    if garbage_model is None:
        print("Loading SEEVIX Garbage and Sanitation YOLO11n model...")

        model_path = (
            BASE_DIR
            / "runs/detect/runs/detect/seevix_runs/"
            / "garbage_sanitation_v1-2/weights/best.pt"
        )

        if not model_path.exists():
            raise FileNotFoundError(
                f"Garbage model not found: {model_path}"
            )

        garbage_model = YOLO(str(model_path))

        print("Garbage and Sanitation YOLO11n model loaded successfully!")

    return garbage_model


# ==========================================
# REQUEST MODEL
# ==========================================

class ComplaintRequest(BaseModel):
    description: str


class ComplaintRequest(BaseModel):
    description: str


# ==========================================
# CATEGORY INFORMATION
# ==========================================

CATEGORY_DETAILS = {

    "Roads": {
        "issue_type": "Road Damage",
        "department": "Road Maintenance"
    },

    "Garbage": {
        "issue_type": "Waste Management",
        "department": "Sanitation Department"
    },

    "Water": {
        "issue_type": "Water or Drainage Problem",
        "department": "Water Supply Department"
    },

    "Streetlight": {
        "issue_type": "Streetlight Problem",
        "department": "Electrical Department"
    },

    "Other": {
        "issue_type": "General Civic Issue",
        "department": "Municipal Corporation"
    }
}


# ==========================================
# TEXT CLASSIFICATION
# ==========================================

def analyse_complaint(description):

    prediction = text_model.predict([description])[0]

    probabilities = text_model.predict_proba([description])[0]

    confidence = float(max(probabilities))

    details = CATEGORY_DETAILS.get(
        prediction,
        CATEGORY_DETAILS["Other"]
    )

    text = description.lower()

    urgent_words = [
        "accident",
        "dangerous",
        "emergency",
        "injury",
        "collapsed",
        "exposed wire"
    ]

    high_words = [
        "large",
        "huge",
        "severe",
        "overflow",
        "blocked",
        "major"
    ]

    if any(word in text for word in urgent_words):
        priority = "Urgent"

    elif any(word in text for word in high_words):
        priority = "High"

    else:
        priority = "Medium"

    return {
        "category": prediction,
        "issue_type": details["issue_type"],
        "suggested_priority": priority,
        "department": details["department"],
        "confidence": round(confidence * 100, 2),
        "analysis_type": "TF-IDF + Logistic Regression"
    }


# ==========================================
# HOME API
# ==========================================

@app.get("/")
def home():

    return {
        "application": "SEEVIX AI Engine",
        "status": "Running",
        "message": "Welcome to SEEVIX AI Service"
    }


# ==========================================
# HEALTH API
# ==========================================

@app.get("/health")
def health_check():

    return {
        "status": "UP",
        "service": "SEEVIX AI Engine",
        "timestamp": datetime.now().isoformat()
    }


# ==========================================
# AI STATUS API
# ==========================================

@app.get("/ai/status")
def ai_status():

    return {
        "ai_engine": "SEEVIX",
        "status": "Running",
        "models": {
            "pothole_detection": "Custom YOLO11n",
            "streetlight_detection": "Extended Custom YOLO11n",
            "text_classification": "TF-IDF + Logistic Regression",
            "image_captioning": "BLIP Image Captioning (CPU)",
            "description_generation": "BLIP only",
            "duplicate_detection": "Not loaded"
        }
    }


# ==========================================
# TEXT CLASSIFICATION API
# ==========================================

@app.post("/ai/classify")
def classify(request: ComplaintRequest):

    if not request.description.strip():

        raise HTTPException(
            status_code=400,
            detail="Complaint description cannot be empty"
        )

    result = analyse_complaint(request.description)

    return {
        "success": True,
        "input": request.description,
        "analysis": result
    }

# ==========================================
# GARBAGE AND SANITATION DETECTION API
# ==========================================

@app.post("/ai/detect-garbage")
async def detect_garbage(file: UploadFile = File(...)):

    if file.content_type not in [
        "image/jpeg",
        "image/png",
        "image/webp"
    ]:
        raise HTTPException(
            status_code=400,
            detail="Please upload a JPG, PNG or WEBP image."
        )

    image_bytes = await file.read()

    try:
        image = Image.open(
            BytesIO(image_bytes)
        ).convert("RGB")

    except (UnidentifiedImageError, OSError):
        raise HTTPException(
            status_code=400,
            detail="Invalid image file."
        )

    try:
        detector = get_garbage_model()

        results = detector.predict(
            source=image,
            conf=0.05,
            verbose=False
        )

        result = results[0]
        detections = []

        if result.boxes is not None:

            for box in result.boxes:

                class_id = int(box.cls.item())
                confidence = float(box.conf.item())

                detections.append({
                    "object": result.names[class_id],
                    "confidence": round(confidence * 100, 2),
                    "bounding_box": [
                        round(float(value), 2)
                        for value in box.xyxy[0].tolist()
                    ]
                })

        annotated = result.plot()
        annotated_rgb = annotated[:, :, ::-1]

        output_image = Image.fromarray(
            np.asarray(annotated_rgb)
        )

        buffer = BytesIO()
        output_image.save(buffer, format="JPEG")

        encoded_image = base64.b64encode(
            buffer.getvalue()
        ).decode("utf-8")

        return {
            "success": True,
            "model": "Garbage and Sanitation YOLO11n",
            "image_size": {
                "width": image.width,
                "height": image.height
            },
            "total_detections": len(detections),
            "detections": detections,
            "annotated_image": encoded_image
        }

    except Exception as error:
        print("Garbage detection error:", error)

        raise HTTPException(
            status_code=500,
            detail="Garbage detection failed. Check the AI server terminal."
        )



# ==========================================
# COMMON IMAGE DETECTION FUNCTION
# ==========================================

def run_detection(image, detector, model_name):

    results = detector.predict(
        source=image,
        conf=0.25,
        verbose=False
    )

    result = results[0]

    detections = []

    if result.boxes is not None:

        for box in result.boxes:

            class_id = int(box.cls.item())

            confidence = float(box.conf.item())

            detections.append({
                "object": result.names[class_id],
                "confidence": round(confidence * 100, 2),
                "bounding_box": [
                    round(float(value), 2)
                    for value in box.xyxy[0].tolist()
                ]
            })

    annotated = result.plot()

    annotated_rgb = annotated[:, :, ::-1]

    output_image = Image.fromarray(
        np.asarray(annotated_rgb)
    )

    buffer = BytesIO()

    output_image.save(
        buffer,
        format="JPEG"
    )

    encoded_image = base64.b64encode(
        buffer.getvalue()
    ).decode("utf-8")

    return {
        "success": True,
        "model": model_name,
        "image_size": {
            "width": image.width,
            "height": image.height
        },
        "total_detections": len(detections),
        "detections": detections,
        "annotated_image": encoded_image
    }


# ==========================================
# IMAGE VALIDATION
# ==========================================

async def read_uploaded_image(file):

    if file.content_type not in [
        "image/jpeg",
        "image/png",
        "image/webp"
    ]:

        raise HTTPException(
            status_code=400,
            detail="Please upload a JPG, PNG or WEBP image."
        )

    image_bytes = await file.read()

    try:

        image = Image.open(
            BytesIO(image_bytes)
        ).convert("RGB")

        return image

    except (UnidentifiedImageError, OSError):

        raise HTTPException(
            status_code=400,
            detail="Invalid image file."
        )


# ==========================================
# POTHOLE IMAGE DETECTION API
# ==========================================

@app.post("/ai/detect-image")
async def detect_image(file: UploadFile = File(...)):

    image = await read_uploaded_image(file)

    try:

        detector = get_yolo_model()

        return run_detection(
            image,
            detector,
            "Pothole YOLO11n"
        )

    except Exception as error:

        print("Pothole detection error:", error)

        raise HTTPException(
            status_code=500,
            detail="Pothole detection failed. Check the AI server terminal."
        )


# ==========================================
# STREETLIGHT DETECTION API
# ==========================================

@app.post("/ai/detect-streetlight")
async def detect_streetlight(file: UploadFile = File(...)):

    image = await read_uploaded_image(file)

    try:

        detector = get_streetlight_model()

        return run_detection(
            image,
            detector,
            "Extended Streetlight YOLO11n"
        )

    except Exception as error:

        print("Streetlight detection error:", error)

        raise HTTPException(
            status_code=500,
            detail="Streetlight detection failed. Check the AI server terminal."
        )

# ==========================================
# WATER LEAKAGE DETECTION API
# ==========================================

@app.post("/ai/detect-waterleak")
async def detect_waterleak(file: UploadFile = File(...)):

    if file.content_type not in [
        "image/jpeg",
        "image/png",
        "image/webp"
    ]:
        raise HTTPException(
            status_code=400,
            detail="Please upload a JPG, PNG or WEBP image."
        )

    image_bytes = await file.read()

    try:
        image = Image.open(
            BytesIO(image_bytes)
        ).convert("RGB")

    except (UnidentifiedImageError, OSError):
        raise HTTPException(
            status_code=400,
            detail="Invalid image file."
        )

    try:
        detector = get_waterleak_model()

        results = detector.predict(
            source=image,
            conf=0.05,
            verbose=False
        )

        result = results[0]
        detections = []

        if result.boxes is not None:

            for box in result.boxes:

                class_id = int(box.cls.item())
                confidence = float(box.conf.item())

                detections.append({
                    "object": result.names[class_id],
                    "confidence": round(confidence * 100, 2),
                    "bounding_box": [
                        round(float(value), 2)
                        for value in box.xyxy[0].tolist()
                    ]
                })

        annotated = result.plot()
        annotated_rgb = annotated[:, :, ::-1]

        output_image = Image.fromarray(
            np.asarray(annotated_rgb)
        )

        buffer = BytesIO()
        output_image.save(buffer, format="JPEG")

        encoded_image = base64.b64encode(
            buffer.getvalue()
        ).decode("utf-8")

        return {
            "success": True,
            "model": "Water Leakage YOLO11n",
            "image_size": {
                "width": image.width,
                "height": image.height
            },
            "total_detections": len(detections),
            "detections": detections,
            "annotated_image": encoded_image
        }

    except Exception as error:
        print("Water Leakage detection error:", error)

        raise HTTPException(
            status_code=500,
            detail="Water Leakage detection failed. Check the AI server terminal."
        )
# ==========================================
# BLIP IMAGE CAPTIONING (LIGHTWEIGHT VERSION)
# ==========================================

caption_processor = None
caption_model = None


def get_blip_model():
    """
    Load the BLIP image-captioning model only once.
    VQA is intentionally removed to reduce latency.
    """

    global caption_processor
    global caption_model

    if caption_model is None:
        print("Loading BLIP Image Captioning model...")

        model_name = "Salesforce/blip-image-captioning-base"

        caption_processor = BlipProcessor.from_pretrained(model_name)
        caption_model = BlipForConditionalGeneration.from_pretrained(model_name)

        # Run locally on CPU
        caption_model.to("cpu")
        caption_model.eval()

        print("BLIP Image Captioning model loaded!")

    return caption_processor, caption_model


def generate_natural_description(image):
    """
    Generate a direct image caption using one BLIP model.
    This is faster than running multiple VQA questions.
    """

    processor, model = get_blip_model()

    inputs = processor(
        images=image,
        return_tensors="pt"
    )

    with torch.inference_mode():
        output = model.generate(
            **inputs,
            max_new_tokens=40,
            num_beams=1
        )

    caption = processor.decode(
        output[0],
        skip_special_tokens=True
    ).strip()

    if not caption:
        raise ValueError("BLIP returned an empty image description.")

    return caption


# ==========================================
# IMAGE CAPTIONING API
# ==========================================

@app.post("/ai/caption-image")
async def caption_image(file: UploadFile = File(...)):
    try:
        image = await read_uploaded_image(file)

        caption = generate_natural_description(image)

        print("\\nSEEVIX image description:")
        print(caption)

        return {
            "success": True,
            "caption": caption,
            "model": "BLIP Image Captioning"
        }

    except HTTPException:
        raise

    except Exception as error:
        print("Image captioning error:", error)

        raise HTTPException(
            status_code=500,
            detail="Image captioning failed. Check the AI server terminal."
        )
