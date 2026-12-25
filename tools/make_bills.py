"""Makes the invented sample bills and their answer key.

Every biller, person, address and account number here is made up.
Run from the project folder:  python3 tools/make_bills.py
Needs: pip install reportlab pillow, and pdftoppm (from poppler) to turn pages into photos.
"""
import csv
import random
import subprocess
import tempfile
from pathlib import Path

from PIL import Image, ImageChops, ImageFilter
from reportlab.lib import colors
from reportlab.lib.pagesizes import A4, letter
from reportlab.pdfgen.canvas import Canvas
from reportlab.platypus import Table, TableStyle

OUT = Path(__file__).resolve().parent.parent / "sample-bills"
PHOTOS = OUT / "photos"
CUSTOMER = ["Robin Example", "12 Sample Street", "Testville"]
NOTE = "Invented sample bill for software testing. Not a real company or a real account."

# file, layout, look, and the four details exactly as the answer key expects them (None = not on the bill).
# "labels" and "shown" are how the same facts are worded on the page.
BILLS = [
    dict(file="electricity-2026-11.pdf", layout="classic", ink="#1f5f8b", biller="Harbour Light Electricity",
         amount="84.20", bill_date="2026-11-12", due_date="2026-12-03",
         shown=("$84.20", "12 November 2026", "3 December 2026"), account="4471 0092 3816",
         labels=("Amount due", "Bill date", "Payment due date"),
         lines=[("Energy used: 312 kWh", "68.64"), ("Daily supply charge", "15.56")],
         extras=[("Billing period", "11 October to 10 November 2026")],
         small="A late fee of $12.00 applies to payments received more than 7 days after the due date."),
    dict(file="electricity-2026-12.pdf", layout="classic", ink="#1f5f8b", biller="Harbour Light Electricity",
         amount="97.45", bill_date="2026-12-11", due_date="2027-01-04",
         shown=("$97.45", "11 December 2026", "4 January 2027"), account="4471 0092 3816",
         labels=("Amount due", "Bill date", "Payment due date"),
         lines=[("Energy used: 371 kWh", "81.62"), ("Daily supply charge", "15.83")],
         extras=[("Billing period", "11 November to 10 December 2026")],
         small="A late fee of $12.00 applies to payments received more than 7 days after the due date."),
    dict(file="mobile-phone.pdf", layout="banner", ink="#6b2fa0", biller="Pebble Mobile",
         amount="42.00", bill_date="2026-12-05", due_date="2026-12-28",
         shown=("$42.00", "Dec 5, 2026", "Dec 28, 2026"), account="PM-20884417",
         labels=("Total to pay", "Issued", "Pay by"),
         lines=[("Unlimited talk plan", "35.00"), ("Extra data: 2 GB", "7.00")],
         extras=[("Next bill", "Jan 5, 2027")],
         small="If we have not received payment 5 days after the pay-by date, a late fee of $8.50 is added."),
    dict(file="internet.pdf", layout="invoice", ink="#0b7a5b", biller="Copperline Internet",
         amount="59.99", bill_date="2026-12-01", due_date="2026-12-31",
         shown=("$59.99", "2026-12-01", "2026-12-31"), account="CL-7730015",
         labels=("Balance due", "Invoice date", "Due date"),
         lines=[("Fibre 200 monthly service", "54.99"), ("Router rental", "5.00")],
         extras=[("Invoice number", "INV-20261201-88")],
         small="To cancel, give 30 days' notice in writing. The router must be returned within 14 days."),
    dict(file="water.pdf", layout="ledger", ink="#22577a", biller="Clearbrook Water",
         amount="131.70", bill_date="2026-12-08", due_date="2027-01-08",
         shown=("$131.70", "08 Dec 2026", "08 Jan 2027"), account="009 318 552",
         labels=("PLEASE PAY", "Statement date", "Payment due"),
         lines=[("Previous balance", "118.40"), ("Payment received, thank you", "-118.40"),
                ("Water used: 41 kL", "88.15"), ("Sewer service", "43.55")],
         extras=[("Meter read on", "03 Dec 2026"), ("Next meter reading", "04 Mar 2027")],
         small="Pay by the due date to avoid interest of 1.5% a month on the unpaid balance."),
    dict(file="gas-overdue-balance.pdf", layout="ledger", ink="#a34a00", biller="Emberway Gas",
         amount="146.35", bill_date="2026-12-14", due_date="2027-01-11",
         shown=("$146.35", "14 Dec 2026", "11 Jan 2027"), account="G-5520 7719",
         labels=("TOTAL AMOUNT DUE", "Date of bill", "Due by"),
         lines=[("Balance brought forward", "61.10"), ("Current charges", "79.25"), ("Late fee", "6.00")],
         extras=[("Previous due date", "10 Dec 2026"), ("Supply may stop after", "25 Jan 2027")],
         small="Smell gas? Leave the building first, then call our emergency line."),
    dict(file="rent.pdf", layout="letter", ink="#333333", biller="Maple Court Lettings",
         amount="1250.00", bill_date="2026-12-15", due_date="2027-01-01",
         shown=("$1,250.00", "15 December 2026", "1 January 2027"), account="Flat 3B",
         labels=None, lines=[], extras=[],
         small="Rent paid more than 5 days late has a charge of $40.00 under clause 7 of the lease."),
    dict(file="credit-card.pdf", layout="banner", ink="#8a1538", biller="Larkspur Card Services",
         amount="318.64", bill_date="2026-12-10", due_date="2027-01-05",
         shown=("$318.64", "December 10, 2026", "January 5, 2027"), account="**** **** **** 2209",
         labels=("New balance", "Statement closing date", "Payment due date"),
         lines=[("Previous balance", "205.11"), ("Payments", "-205.11"), ("Purchases", "318.64")],
         extras=[("Minimum payment", "$25.00"), ("Credit limit", "$4,000.00")],
         small="Late payment warning: if the minimum payment is late you may pay a fee of up to $29.00."),
    dict(file="home-insurance.pdf", layout="invoice", ink="#2d3a8c", biller="Fernhill Home Insurance",
         amount="684.00", bill_date="2026-11-27", due_date="2027-01-15",
         shown=("$684.00", "27/Nov/2026", "15/Jan/2027"), account="FH-HOME-61182",
         labels=("Premium payable", "Notice date", "Pay no later than"),
         lines=[("Building cover", "512.00"), ("Contents cover", "172.00")],
         extras=[("Cover starts", "20/Jan/2027"), ("Cover ends", "19/Jan/2028")],
         small="Cover stops if the premium is not paid by the date shown. There is no grace period."),
    dict(file="gym-no-due-date.pdf", layout="letter", ink="#333333", biller="Ironwood Gym",
         amount="39.00", bill_date="2026-12-18", due_date=None,
         shown=("$39.00", "18 December 2026", None), account="Member 10457",
         labels=None, lines=[], extras=[],
         small="You can freeze your membership once a year for up to 60 days."),
    dict(file="pet-plan-long.pdf", layout="banner", ink="#7a4b00", biller="Quillhaven Pet Plan",
         amount="231.60", bill_date="2026-12-09", due_date="2027-01-06",
         shown=("$231.60", "9 December 2026", "6 January 2027"), account="QP-3390 1178",
         labels=("Amount to pay", "Bill date", "Pay by"),
         lines=[("Yearly plan for Biscuit (dog)", "204.00"), ("Dental add-on", "27.60")],
         extras=[("Plan starts", "10 January 2027")],
         small="The terms on the next two pages are part of this plan.",
         terms=[
             ("1. Paying for the plan", [
                 "The plan is paid once a year. You can ask to pay in 12 monthly parts instead,",
                 "which adds 4% to the yearly price.",
                 "If payment is late, a charge of $15.00 is added after 10 days.",
                 "If we have not been paid after 30 days, the plan ends and claims are refused."]),
             ("2. What the plan covers", [
                 "Vet treatment for illness and injury is covered up to $6,000.00 in each plan year.",
                 "You pay the first $90.00 of every claim.",
                 "Two routine check-ups a year are included at no cost.",
                 "The dental add-on covers one cleaning a year, up to $250.00."]),
             ("3. What the plan does not cover", [
                 "Illness that starts in the first 14 days of a new plan is not covered.",
                 "Injuries are covered from the first day.",
                 "Breeding, grooming and special food are never covered.",
                 "Anything a vet noted before the plan began is not covered."]),
             ("4. Making a claim", [
                 "Send your claim within 90 days of the treatment, with the vet's receipt.",
                 "We pay approved claims within 8 working days.",
                 "If a claim is refused, you can ask for a second review within 45 days."]),
             ("5. Travel", [
                 "Your pet is covered on trips abroad of up to 28 days at a time.",
                 "Emergency boarding is paid at up to $35.00 a night if you are in hospital."]),
             ("6. Changing or ending the plan", [
                 "You can cancel within 21 days of the start date for a full refund, if you have not claimed.",
                 "After that, a cancellation fee of $25.00 is taken from any refund.",
                 "Tell us about a change of address within 60 days.",
                 "The price rises by 10% when a dog reaches the age of 8."]),
             ("7. Extra help", [
                 "Members can speak to a vet nurse by video at any hour.",
                 "A second pet in the same home gets 12% off its own plan."]),
         ]),
]

# These exist only as photos, so nothing about them can come from a PDF.
PHOTO_ONLY = [
    dict(file="dentist.jpg", layout="classic", ink="#0b6e6e", biller="Willowmere Dental",
         amount="165.50", bill_date="2026-12-16", due_date="2027-01-13",
         shown=("$165.50", "16 December 2026", "13 January 2027"), account="WD-55120",
         labels=("Amount due", "Invoice date", "Please pay by"),
         lines=[("Check-up and X-ray", "95.00"), ("Filling, one tooth", "70.50")],
         extras=[("Next visit", "17 June 2027")],
         small="Missed visits are charged at $45.00 unless you tell us 24 hours before."),
]

# photo, the PDF it is taken of, tilt in degrees, blur, and turn in degrees (a phone held sideways)
PHOTOS_OF_PDFS = [
    ("water.jpg", "water.pdf", 3.0, 0.8, 0),
    ("mobile-phone.jpg", "mobile-phone.pdf", -4.5, 1.0, 0),
    ("credit-card-sideways.jpg", "credit-card.pdf", 2.0, 0.8, 90),
    ("unreadable.jpg", "water.pdf", 5.0, 16, 0),
]


def money(text):
    return f"-${text[1:]}" if text.startswith("-") else f"${text}"


def charges(c, bill, x, y, width, ink):
    rows = [["Description", "Amount"]] + [[name, money(cost)] for name, cost in bill["lines"]]
    table = Table(rows, colWidths=[width - 90, 90], rowHeights=22)
    table.setStyle(TableStyle([
        ("BACKGROUND", (0, 0), (-1, 0), ink), ("TEXTCOLOR", (0, 0), (-1, 0), colors.white),
        ("ALIGN", (1, 0), (1, -1), "RIGHT"), ("LINEBELOW", (0, 1), (-1, -1), 0.4, colors.lightgrey),
        ("FONTSIZE", (0, 0), (-1, -1), 10)]))
    _, height = table.wrapOn(c, width, 400)
    table.drawOn(c, x, y - height)
    return y - height


def facts(bill):
    total, issued, due = bill["labels"]
    return [(issued, bill["shown"][1]), (due, bill["shown"][2])] + bill["extras"], (total, bill["shown"][0])


def text_lines(c, lines, x, y, size=10, font="Helvetica", lead=15):
    c.setFont(font, size)
    for line in lines:
        c.drawString(x, y, line)
        y -= lead
    return y


def classic(c, w, h, bill, ink):
    """Name at the top, details in a box on the right."""
    c.setFillColor(ink)
    text_lines(c, [bill["biller"]], 50, h - 70, 20, "Helvetica-Bold")
    c.setFillColor(colors.black)
    text_lines(c, CUSTOMER + [f"Account number: {bill['account']}"], 50, h - 120)
    rows, total = facts(bill)
    c.setStrokeColor(ink)
    c.rect(300, h - 215, w - 350, 115)
    y = h - 122
    for label, value in rows:
        text_lines(c, [f"{label}:"], 312, y, 9)
        text_lines(c, [value], 312, y - 12, 10, "Helvetica-Bold")
        y -= 31
    y = charges(c, bill, 50, h - 250, w - 100, ink)
    text_lines(c, [f"{total[0]}: {total[1]}"], 50, y - 40, 16, "Helvetica-Bold")


def banner(c, w, h, bill, ink):
    """Coloured band with the total in large type; labels above values."""
    c.setFillColor(ink)
    c.rect(0, h - 150, w, 150, stroke=0, fill=1)
    c.setFillColor(colors.white)
    rows, total = facts(bill)
    text_lines(c, [bill["biller"]], 40, h - 50, 18, "Helvetica-Bold")
    text_lines(c, [total[0]], 40, h - 90, 10)
    text_lines(c, [total[1]], 40, h - 120, 26, "Helvetica-Bold")
    c.setFillColor(colors.black)
    x = 40
    for label, value in rows:
        text_lines(c, [label], x, h - 185, 9)
        text_lines(c, [value], x, h - 201, 11, "Helvetica-Bold")
        x += 135
    text_lines(c, CUSTOMER + [f"Account {bill['account']}"], 40, h - 240)
    charges(c, bill, 40, h - 320, w - 80, ink)


def invoice(c, w, h, bill, ink):
    """Business invoice: details top right, biller only in the header and the payment line."""
    c.setFillColor(ink)
    c.setFont("Times-Bold", 26)
    c.drawRightString(w - 50, h - 70, "INVOICE")
    c.setFillColor(colors.black)
    text_lines(c, [bill["biller"], "PO Box 100, Testville"], 50, h - 65, 12, "Times-Bold")
    rows, total = facts(bill)
    c.setFont("Times-Roman", 11)
    y = h - 110
    for label, value in rows + [("Customer number", bill["account"])]:
        c.drawRightString(w - 160, y, label)
        c.drawRightString(w - 50, y, value)
        y -= 17
    text_lines(c, ["Bill to:"] + CUSTOMER, 50, h - 110, 11, "Times-Roman")
    y = charges(c, bill, 50, h - 220, w - 100, ink)
    c.setFont("Times-Bold", 14)
    c.drawRightString(w - 50, y - 30, f"{total[0]}  {total[1]}")
    text_lines(c, [f"Make payment to {bill['biller']}, quoting your customer number."], 50, y - 80, 11, "Times-Roman")


def ledger(c, w, h, bill, ink):
    """Statement with a running list of old and new charges, and a tear-off slip at the bottom."""
    text_lines(c, [bill["biller"].upper()], 50, h - 60, 15, "Courier-Bold")
    rows, total = facts(bill)
    y = text_lines(c, CUSTOMER + [f"Acct {bill['account']}", ""], 50, h - 90, 10, "Courier")
    y = text_lines(c, [f"{label:<24}{value}" for label, value in rows], 50, y, 10, "Courier")
    y = charges(c, bill, 50, y - 15, w - 100, ink)
    text_lines(c, [f"{total[0]}   {total[1]}"], 50, y - 35, 15, "Courier-Bold")
    c.setDash(4, 3)
    c.line(30, 190, w - 30, 190)
    c.setDash()
    text_lines(c, [f"Return this slip to {bill['biller']}", f"{rows[1][0]}: {rows[1][1]}",
                   f"Amount enclosed: ________"], 50, 165, 10, "Courier")


def letter_layout(c, w, h, bill, ink):
    """No labels at all: the details are inside sentences."""
    text_lines(c, [bill["biller"]], 60, h - 70, 16, "Times-Bold")
    y = text_lines(c, [bill["shown"][1], ""] + CUSTOMER + [f"Ref: {bill['account']}", ""], 60, h - 105, 12, "Times-Roman", 17)
    amount, _, due = bill["shown"]
    if due:
        body = ["Dear Robin,", "", f"The rent for your flat for January is {amount}. Please make sure it",
                f"reaches us on or before {due}.", "",
                "The next inspection of the building is on 20 January 2027.", "", "Yours sincerely,", bill["biller"]]
    else:
        body = ["Hi Robin,", "", f"Your membership fee this month is {amount}. We collect it automatically",
                "from your saved card, so there is nothing you need to do.", "",
                "The gym is closed on 1 January 2027.", "", "See you soon,", bill["biller"]]
    text_lines(c, body, 60, y, 12, "Times-Roman", 17)


LAYOUTS = dict(classic=classic, banner=banner, invoice=invoice, ledger=ledger, letter=letter_layout)


def terms_pages(c, w, h, bill):
    """The small print of the long bill, half of it on each of two more pages."""
    sections = bill["terms"]
    for part in (sections[:4], sections[4:]):
        c.showPage()
        y = h - 70
        for heading, lines in part:
            y = text_lines(c, [heading], 50, y, 11, "Helvetica-Bold", 18)
            y = text_lines(c, lines, 50, y) - 14


def draw(bill, path, size):
    w, h = size
    c = Canvas(str(path), pagesize=size, invariant=1)
    c.setTitle("Sample bill")
    LAYOUTS[bill["layout"]](c, w, h, bill, colors.HexColor(bill["ink"]))
    c.setFillColor(colors.black)
    text_lines(c, [bill["small"]], 50, 85, 8)
    c.setFillColor(colors.grey)
    text_lines(c, [NOTE], 50, 40, 7)
    if "terms" in bill:
        c.setFillColor(colors.black)
        terms_pages(c, w, h, bill)
    c.save()


def photograph(pdf, jpg, tilt, blur, turn):
    """Makes a page look like a phone photo: tilted on a desk, unevenly lit, slightly soft and grainy."""
    with tempfile.TemporaryDirectory() as folder:
        subprocess.run(["pdftoppm", "-r", "130", "-f", "1", "-l", "1", "-singlefile", "-png",
                        str(pdf), f"{folder}/page"], check=True)
        page = Image.open(f"{folder}/page.png").convert("RGB")
    desk = Image.new("RGB", (page.width + 260, page.height + 260), (112, 84, 60))
    sheet = Image.new("L", page.size, 255).rotate(tilt, expand=True, resample=Image.BICUBIC)
    desk.paste(page.rotate(tilt, expand=True, resample=Image.BICUBIC), (60, 60), sheet)
    # Light falls off towards one corner.
    down = Image.linear_gradient("L").resize(desk.size)
    across = Image.linear_gradient("L").rotate(90).resize(desk.size)
    shade = Image.blend(down, across, 0.5).point(lambda v: 150 + v * 105 // 255)
    photo = ImageChops.multiply(desk, Image.merge("RGB", (shade, shade, shade)))
    photo = photo.filter(ImageFilter.GaussianBlur(blur))
    random.seed(jpg.name)
    small = (photo.width // 2, photo.height // 2)
    grain = Image.frombytes("L", small, random.randbytes(small[0] * small[1])).resize(photo.size)
    photo = Image.blend(photo, Image.merge("RGB", (grain, grain, grain)), 0.05)
    photo.rotate(turn, expand=True).save(jpg, quality=80)


def write_answers(folder, rows):
    with open(folder / "known-answers.csv", "w", newline="") as f:
        out = csv.writer(f, lineterminator="\n")
        out.writerow(["file", "biller", "amount", "bill_date", "due_date"])
        for file, b in rows:
            out.writerow([file, b["biller"], b["amount"], b["bill_date"], b["due_date"] or ""])


def main():
    PHOTOS.mkdir(parents=True, exist_ok=True)
    for index, bill in enumerate(BILLS):
        draw(bill, OUT / bill["file"], A4 if index % 2 else letter)
    write_answers(OUT, [(b["file"], b) for b in BILLS])

    by_file = {b["file"]: b for b in BILLS}
    answers = []
    for photo, pdf, tilt, blur, turn in PHOTOS_OF_PDFS:
        photograph(OUT / pdf, PHOTOS / photo, tilt, blur, turn)
        if photo != "unreadable.jpg":
            answers.append((photo, by_file[pdf]))
    for bill in PHOTO_ONLY:
        with tempfile.TemporaryDirectory() as folder:
            draw(bill, Path(folder) / "page.pdf", letter)
            photograph(Path(folder) / "page.pdf", PHOTOS / bill["file"], -2.5, 0.9, 0)
        answers.append((bill["file"], bill))
    write_answers(PHOTOS, answers)
    print(f"Wrote {len(BILLS)} PDFs and {len(PHOTOS_OF_PDFS) + len(PHOTO_ONLY)} photos to {OUT}")


if __name__ == "__main__":
    main()
