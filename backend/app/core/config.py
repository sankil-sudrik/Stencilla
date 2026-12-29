from pydantic import model_validator
from pydantic_settings import BaseSettings

DEV_JWT_SECRET = "dev-secret-change-in-prod"


class Settings(BaseSettings):
    APP_NAME: str = "Stencilla"
    JWT_SECRET: str = DEV_JWT_SECRET
    JWT_ALGORITHM: str = "HS256"
    ACCESS_TOKEN_EXPIRE_MINUTES: int = 60 * 24 * 30  # 30 days

    # Supabase Postgres connection string (Project Settings > Database > Connection string > URI)
    DATABASE_URL: str = ""
    SUPABASE_URL: str = ""
    SUPABASE_ANON_KEY: str = ""

    GROQ_API_KEY: str = ""
    GROQ_VISION_MODEL: str = "qwen/qwen3.8-27b"
    GROQ_TEXT_MODEL: str = "openai/gpt-oss-120b"

    # Outfit pictures (Cloudflare Workers AI). Leave empty to switch the feature off.
    CLOUDFLARE_ACCOUNT_ID: str = ""
    CLOUDFLARE_API_TOKEN: str = ""
    CLOUDFLARE_IMAGE_MODEL: str = "@cf/black-forest-labs/flux-2-klein-4b"  # any FLUX.2 model takes the same request

    # Codes by email, for a forgotten password and to confirm an address (Brevo). Leave the key empty to switch both off.
    EMAIL_API_KEY: str = ""
    EMAIL_FROM: str = "stencilla.ai@gmail.com"  # must be confirmed as a sender there

    # Safety limits per day; TOTAL is for everybody together, below what the AI services give free (100 answers of each kind,
    # and a second try uses one more; about 90 pictures). What one person gets is in core/plans.py.
    PICTURES_PER_DAY_TOTAL: int = 85
    SCANS_PER_DAY: int = 30
    SCANS_PER_DAY_TOTAL: int = 45
    SUGGESTIONS_PER_DAY_TOTAL: int = 45
    TIPS_PER_DAY_TOTAL: int = 40
    SIGN_UPS_PER_DAY: int = 50
    EMAILS_PER_DAY: int = 5
    EMAILS_PER_DAY_TOTAL: int = 250  # the free plan sends 300

    # Keeps AI answers so the same photo or closet is not sent twice (Upstash Redis). Leave empty to switch it off.
    UPSTASH_REDIS_REST_URL: str = ""
    UPSTASH_REDIS_REST_TOKEN: str = ""

    # Times, traces and logs in Grafana Cloud. Empty is off; its password goes in OTEL_EXPORTER_OTLP_HEADERS, which the
    # OpenTelemetry library reads itself.
    OTEL_EXPORTER_OTLP_ENDPOINT: str = ""

    REQUESTS_PER_MINUTE: int = 300  # per internet address; many phones of one mobile network share an address

    RENDER: bool = False  # Render sets this to true on every service
    RENDER_GIT_COMMIT: str = ""  # and this to the version that runs

    model_config = {"env_file": ".env", "extra": "ignore"}

    @model_validator(mode="after")
    def _require_production_config(self):
        # The dev fallbacks would mean forgeable tokens and a database wiped on every restart.
        if self.RENDER and (not self.DATABASE_URL or self.JWT_SECRET in ("", DEV_JWT_SECRET)):
            raise ValueError("DATABASE_URL and JWT_SECRET must be set in production")
        return self


settings = Settings()
